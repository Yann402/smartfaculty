using System.Diagnostics;
using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using Prometheus;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Donnees;
using SmartFaculty.Ia.Evenements;
using SmartFaculty.Ia.Fournisseurs;

namespace SmartFaculty.Ia.Generation;

/// <summary>
/// Exécute les tâches : QUEUED, RUNNING, puis COMPLETED ou FAILED.
/// L'état RUNNING est enregistré AVANT l'appel au fournisseur : après un arrêt brutal, la tâche est déclarée en échec
/// au lieu d'être relancée toute seule, pour éviter un second appel facturé.
/// </summary>
public class Executeur(IServiceScopeFactory portees, IConfiguration config, ILogger<Executeur> log) : BackgroundService
{
    private static readonly Counter Taches = Metrics.CreateCounter("smartfaculty_ia_taches_total", "Tâches IA terminées", "modele", "statut");
    private static readonly Histogram Duree = Metrics.CreateHistogram("smartfaculty_ia_duree_secondes", "Durée des générations",
        new HistogramConfiguration { LabelNames = ["modele"], Buckets = [1, 2, 5, 10, 20, 40, 80, 160] });
    private static readonly Counter Tokens = Metrics.CreateCounter("smartfaculty_ia_tokens_total", "Tokens consommés", "modele", "sens");

    protected override Task ExecuteAsync(CancellationToken arret) =>
        Task.WhenAll(Enumerable.Range(0, config.GetValue("IA_TACHES_PARALLELES", 2)).Select(_ => Boucle(arret)));

    private async Task Boucle(CancellationToken arret)
    {
        while (!arret.IsCancellationRequested)
        {
            var travail = false;
            try
            {
                await CloreLesInterrompues(arret);
                if (await Reserver(arret) is { } id)
                {
                    travail = true;
                    await Executer(id, arret);
                }
            }
            catch (Exception ex) when (!arret.IsCancellationRequested)
            {
                log.LogError(ex, "Exécuteur IA");
            }
            if (!travail)
            {
                await Task.Delay(500, arret).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
            }
        }
    }

    /// <summary>"skip locked" : deux exécuteurs, même sur deux instances, ne prennent jamais la même tâche.</summary>
    private async Task<Guid?> Reserver(CancellationToken ct)
    {
        using var portee = portees.CreateScope();
        var db = portee.ServiceProvider.GetRequiredService<BaseDonnees>();
        var ids = await db.Database.SqlQuery<Guid>($"""
            update generation_job set statut = 'RUNNING', demarre_le = now()
            where id = (select id from generation_job where statut = 'QUEUED' order by cree_le limit 1 for update skip locked)
            returning id as "Value"
            """).ToListAsync(ct);
        return ids.Count == 0 ? null : ids[0];
    }

    private async Task CloreLesInterrompues(CancellationToken ct)
    {
        using var portee = portees.CreateScope();
        var db = portee.ServiceProvider.GetRequiredService<BaseDonnees>();
        var limite = DateTimeOffset.UtcNow.AddMinutes(-10); // bien au-delà du délai maximal d'un appel
        foreach (var j in await db.Jobs.Where(j => j.Statut == StatutJob.RUNNING && j.DemarreLe < limite).OrderBy(j => j.CreeLe).Take(20).ToListAsync(ct))
        {
            Terminer(j, "TACHE_INTERROMPUE", "Le service s'est arrêté pendant la génération. Relancez la demande.",
                portee.ServiceProvider.GetRequiredService<IPublication>());
        }
        await db.SaveChangesAsync(ct);
    }

    private async Task Executer(Guid id, CancellationToken arret)
    {
        using var portee = portees.CreateScope();
        var sp = portee.ServiceProvider;
        var db = sp.GetRequiredService<BaseDonnees>();
        var publication = sp.GetRequiredService<IPublication>();
        var job = await db.Jobs.SingleAsync(j => j.Id == id, arret);
        Correlation.Courant = job.CorrelationId;
        var modele = await db.Modeles.SingleAsync(m => m.Id == job.ModeleId, arret);
        var chrono = Stopwatch.StartNew();
        try
        {
            var prompt = await db.Prompts.Where(p => p.Type == job.Type && p.Actif).OrderByDescending(p => p.Version).FirstAsync(arret);
            job.PromptVersion = prompt.Version;
            var p = JsonSerializer.Deserialize<Parametres>(job.Parametres, Hebergement.Json)!;
            var texte = Prompts.Rediger(prompt, p, ValidateurSortie.LireSchema(prompt.Schema));
            var fournisseur = sp.GetServices<ILLMProvider>().Single(f => f.Type == modele.Fournisseur);
            var validateur = sp.GetRequiredService<ValidateurSortie>();

            var r = await Appeler(fournisseur, modele, texte, job, p, arret);
            var (json, erreur) = await validateur.Valider(r.Contenu, prompt.Schema);
            if (json is null)
            {
                // Une seule demande de correction, puis on renonce : pas de boucle d'appels facturés
                log.LogWarning("Sortie non conforme de {Modele} : {Erreur}", modele.Id, erreur);
                var r2 = await Appeler(fournisseur, modele, texte + "\n\nTa réponse précédente était invalide (" + erreur +
                    "). Renvoie uniquement le JSON complet et corrigé.", job, p, arret);
                r = r2 with { TokensEntree = r.TokensEntree + r2.TokensEntree, TokensSortie = r.TokensSortie + r2.TokensSortie, Cout = r.Cout + r2.Cout };
                (json, erreur) = await validateur.Valider(r.Contenu, prompt.Schema);
            }
            job.Resultat = new ResultatGeneration
            {
                JobId = job.Id, Contenu = json ?? r.Contenu, Valide = json is not null, TokensEntree = r.TokensEntree,
                TokensSortie = r.TokensSortie, LatenceMs = chrono.ElapsedMilliseconds, Cout = r.Cout
            };
            db.Add(job.Resultat);
            Terminer(job, json is null ? "SORTIE_INVALIDE" : null,
                json is null ? "Le modèle n'a pas respecté le format attendu. Relancez ou changez de modèle." : null, publication);
        }
        catch (FournisseurException ex)
        {
            Terminer(job, ex.Code, ex.Message, publication);
        }
        catch (Exception ex) when (!arret.IsCancellationRequested)
        {
            log.LogError(ex, "Génération {Id}", id);
            Terminer(job, "ERREUR_INTERNE", "Erreur interne pendant la génération.", publication);
        }
        await db.SaveChangesAsync(CancellationToken.None); // résultat et événement dans la même transaction
        Duree.WithLabels(modele.Id).Observe(chrono.Elapsed.TotalSeconds);
        Taches.WithLabels(modele.Id, job.Statut.ToString()).Inc();
        Tokens.WithLabels(modele.Id, "entree").Inc(job.Resultat?.TokensEntree ?? 0);
        Tokens.WithLabels(modele.Id, "sortie").Inc(job.Resultat?.TokensSortie ?? 0);
        log.LogInformation("Génération {Id} {Type} : {Statut} en {Duree} ms", id, job.Type, job.Statut, chrono.ElapsedMilliseconds);
    }

    private static Task<GenerationResult> Appeler(ILLMProvider f, ModeleIa m, string prompt, GenerationJob j, Parametres p, CancellationToken ct) =>
        f.GenerateAsync(new GenerationRequest(m, Prompts.Systeme, prompt, j.Type, p.Sujet, p.Chapitre), ct);

    private static void Terminer(GenerationJob j, string? code, string? message, IPublication publication)
    {
        j.Statut = code is null ? StatutJob.COMPLETED : StatutJob.FAILED;
        j.ErreurCode = code;
        j.ErreurMessage = message;
        j.TermineLe = DateTimeOffset.UtcNow;
        Annoncer(j, publication);
    }

    public static void Annoncer(GenerationJob j, IPublication publication) =>
        publication.Publier("ai.results", j.Statut == StatutJob.COMPLETED ? "ContentGenerationCompleted" : "ContentGenerationFailed", j.Id, 1, new
        {
            type = j.Type, modelId = j.ModeleId,
            contenu = j.Statut == StatutJob.COMPLETED ? JsonSerializer.Deserialize<JsonElement>(j.Resultat!.Contenu) : (JsonElement?)null,
            tokensEntree = j.Resultat?.TokensEntree, tokensSortie = j.Resultat?.TokensSortie, latenceMs = j.Resultat?.LatenceMs,
            erreurCode = j.ErreurCode, erreurMessage = j.ErreurMessage
        });
}

using System.Text;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Contenus;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Referentiel;

namespace SmartFaculty.Pedagogique.Generation;

/// <summary>Demander, suivre, puis insérer une proposition de l'IA. L'insertion est toujours une décision de l'enseignant.</summary>
[ApiController]
[Route("api/modules-pedagogiques/{moduleId:guid}/generations")]
[Tags("Génération IA")]
public class GenerationsController(BaseDonnees db, Editeur editeur, IServiceIa ia, Utilisateur u) : ControllerBase
{
    private static readonly HashSet<TypeGeneration> SurLeModule = [TypeGeneration.CHAPTER_PLAN, TypeGeneration.OBJECTIVES, TypeGeneration.PREREQUISITES];

    /// <summary>Répond 202 avec un identifiant ; consulter ensuite la demande jusqu'à TERMINEE ou ECHOUEE.</summary>
    [HttpPost]
    public async Task<IActionResult> Demander(Guid moduleId, GenerationRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(moduleId, ct);
        var type = r.Type!.Value;
        var chapitre = r.ChapitreId is { } c
            ? m.Chapitres.FirstOrDefault(x => x.Id == c) ?? throw MetierException.Introuvable("CHAPITRE_INTROUVABLE", "Chapitre introuvable : " + c)
            : SurLeModule.Contains(type) ? null : throw MetierException.Invalide("CHAPITRE_REQUIS", "Ce type de contenu se génère pour un chapitre.");
        var precedent = r.AmeliorerId is { } p
            ? await db.Demandes.FirstOrDefaultAsync(x => x.Id == p && x.ModulePedagogiqueId == m.Id && x.Type == type, ct)
                ?? throw MetierException.Introuvable("DEMANDE_INTROUVABLE", "Demande à améliorer introuvable.")
            : null;
        var d = new DemandeGeneration
        {
            Id = Guid.NewGuid(), ModulePedagogiqueId = m.Id, ChapitreId = chapitre?.Id, DemandeurId = u.Id, Type = type, ModelId = r.ModelId
        };
        db.Demandes.Add(d);
        // Aucun nom ni identifiant de personne n'est transmis
        await ia.Demander(d, new
        {
            sujet = m.Titre, chapitre = chapitre?.Titre, niveau = m.Niveau, langue = r.Langue ?? "fr", volumeHoraire = r.VolumeHoraire,
            objectifs = r.Objectifs ?? m.Objectifs.Select(o => o.Libelle).Take(20).ToList(),
            prerequis = r.Prerequis ?? m.Prerequis.Select(x => x.Description).Take(20).ToList(),
            instructions = r.Instructions, contenuPrecedent = precedent?.Proposition
        }, ct);
        await db.SaveChangesAsync(ct); // en V2 : demande et événement dans la même transaction
        return Accepted($"/api/modules-pedagogiques/{m.Id}/generations/{d.Id}", DemandeVue.De(d));
    }

    [HttpGet]
    public async Task<IEnumerable<DemandeVue>> Historique(Guid moduleId, CancellationToken ct)
    {
        await editeur.Module(moduleId, ct);
        return (await db.Demandes.Where(d => d.ModulePedagogiqueId == moduleId).OrderByDescending(d => d.CreeLe).Take(50).ToListAsync(ct))
            .Select(DemandeVue.De);
    }

    [HttpGet("{id:guid}")]
    public async Task<DemandeVue> Consulter(Guid moduleId, Guid id, CancellationToken ct)
    {
        await editeur.Module(moduleId, ct);
        var d = await Demande(moduleId, id, ct);
        if (d.Statut == StatutDemande.EN_ATTENTE)
        {
            await ia.Actualiser(d, ct);
            await db.SaveChangesAsync(ct);
        }
        return DemandeVue.De(d);
    }

    /// <summary>Insère la proposition (corrigée ou non) dans le brouillon. Les éléments ajoutés restent "à réviser".</summary>
    [HttpPost("{id:guid}/application")]
    public async Task<ModuleDetail> Appliquer(Guid moduleId, Guid id, ApplicationRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(moduleId, ct);
        var d = await Demande(moduleId, id, ct);
        if (d.Statut != StatutDemande.TERMINEE)
        {
            throw MetierException.Conflit("PROPOSITION_INDISPONIBLE", "Cette demande n'a pas de proposition à insérer : " + d.Statut);
        }
        var contenu = Propositions.Verifier(d.Type, r.Contenu?.GetRawText() ?? d.Proposition!);
        var chapitre = d.ChapitreId is { } c
            ? m.Chapitres.FirstOrDefault(x => x.Id == c) ?? throw MetierException.Conflit("CHAPITRE_SUPPRIME", "Le chapitre visé n'existe plus.")
            : null;
        Inserer(m, chapitre, d.Type, contenu);
        d.Statut = StatutDemande.APPLIQUEE; // une seconde insertion serait refusée
        await editeur.Enregistrer(m, ct);
        return Vues.Detail(m);
    }

    private async Task<DemandeGeneration> Demande(Guid moduleId, Guid id, CancellationToken ct) =>
        await db.Demandes.FirstOrDefaultAsync(d => d.Id == id && d.ModulePedagogiqueId == moduleId, ct)
        ?? throw MetierException.Introuvable("DEMANDE_INTROUVABLE", "Demande introuvable : " + id);

    private static void Inserer(ModulePedagogique m, Chapitre? chapitre, TypeGeneration type, object contenu)
    {
        switch (contenu)
        {
            case PlanIa plan:
                m.Description ??= plan.Description;
                foreach (var x in plan.Chapitres)
                {
                    var c = new Chapitre
                    {
                        Id = Guid.NewGuid(), Titre = x.Titre, Description = x.Description, Ordre = Editeur.OrdreSuivant(m.Chapitres),
                        GenereParIa = true, AReviser = true
                    };
                    c.Objectifs.AddRange((x.Objectifs ?? []).Select(o => new Objectif { Id = Guid.NewGuid(), Libelle = o }));
                    c.Prerequis.AddRange((x.Prerequis ?? []).Select(p => new Prerequis { Id = Guid.NewGuid(), Cible = TypeCible.CONCEPT, Description = p }));
                    foreach (var titre in x.Sections ?? [])
                    {
                        // Section vide à remplir : le chapitre porte déjà la marque "à réviser"
                        c.Sections.Add(new Section { Id = Guid.NewGuid(), Titre = titre, Ordre = Editeur.OrdreSuivant(c.Sections), GenereParIa = true });
                    }
                    m.Chapitres.Add(c);
                }
                break;
            case SectionsIa s:
                foreach (var x in s.Sections)
                {
                    // Une section vide de même titre, issue du plan, est remplie plutôt que dupliquée
                    var vide = chapitre!.Sections.FirstOrDefault(y => y.Texte == "" && string.Equals(y.Titre, x.Titre, StringComparison.OrdinalIgnoreCase));
                    if (vide is not null)
                    {
                        (vide.Texte, vide.AReviser) = (x.Contenu, true);
                        continue;
                    }
                    chapitre.Sections.Add(new Section
                    {
                        Id = Guid.NewGuid(), Titre = x.Titre, Texte = x.Contenu, Ordre = Editeur.OrdreSuivant(chapitre.Sections), GenereParIa = true, AReviser = true
                    });
                }
                break;
            case QuizIa q:
                chapitre!.Activites.Add(Activite(chapitre, TypeActivite.QUIZ, q.Titre, "Une seule bonne réponse par question.",
                    Enoncer(q, (i, x) => string.Join("\n", x.Choix.Select((t, n) => $"- {(char)('A' + n)}. {t}"))),
                    Enoncer(q, (i, x) => $"Réponse {(char)('A' + x.BonneReponse)}. {x.Explication}"), null));
                break;
            case ListeIa l when type == TypeGeneration.OBJECTIVES:
                var objectifs = l.Elements.Select(e => new Objectif { Id = Guid.NewGuid(), Libelle = e.Libelle, Description = e.Description });
                (chapitre?.Objectifs ?? m.Objectifs).AddRange(objectifs);
                break;
            case ListeIa l:
                var prerequis = l.Elements.Select(e => new Prerequis
                {
                    Id = Guid.NewGuid(), Cible = TypeCible.CONCEPT, Description = string.IsNullOrWhiteSpace(e.Description) ? e.Libelle : $"{e.Libelle} : {e.Description}"
                });
                (chapitre?.Prerequis ?? m.Prerequis).AddRange(prerequis);
                break;
            case ActiviteIa a:
                var t = type switch
                {
                    TypeGeneration.TD => TypeActivite.TD, TypeGeneration.TP => TypeActivite.TP, TypeGeneration.CASE_STUDY => TypeActivite.ETUDE_DE_CAS,
                    TypeGeneration.PROJECT => TypeActivite.PROJET, _ => TypeActivite.EXERCICES
                };
                chapitre!.Activites.Add(Activite(chapitre, t, a.Titre, a.Consigne, a.Contenu, a.Corrige, a.DureeMinutes));
                break;
        }
    }

    private static Activite Activite(Chapitre c, TypeActivite type, string titre, string consigne, string contenu, string corrige, int? duree) => new()
    {
        Id = Guid.NewGuid(), Type = type, Titre = titre, Consigne = consigne, Texte = contenu, Corrige = corrige, DureeMinutes = duree,
        Ordre = Editeur.OrdreSuivant(c.Activites), GenereParIa = true, AReviser = true
    };

    private static string Enoncer(QuizIa q, Func<int, QuestionIa, string> detail)
    {
        var s = new StringBuilder();
        for (var i = 0; i < q.Questions.Count; i++)
        {
            s.Append($"**{i + 1}. {q.Questions[i].Enonce}**\n\n{detail(i, q.Questions[i])}\n\n");
        }
        return s.ToString().TrimEnd();
    }
}

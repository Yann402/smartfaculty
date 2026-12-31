using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Evenements;
using SmartFaculty.Pedagogique.Generation;

namespace SmartFaculty.Pedagogique.Referentiel;

/// <summary>V2 : répond avec les copies locales, sans appel réseau.</summary>
public class ReferentielProjections(BaseDonnees db) : IReferentiel
{
    public async Task<ModuleInfo> Module(Guid moduleId, CancellationToken ct)
    {
        var m = await db.ProjectionsModules.AsNoTracking().FirstOrDefaultAsync(x => x.ModuleId == moduleId, ct);
        if (m is not null)
        {
            return new ModuleInfo(m.ModuleId, m.Intitule, m.FiliereId, m.FaculteId, m.Actif);
        }
        // Projection vide : rien n'a encore été reçu, on ne peut pas affirmer que le module n'existe pas
        throw await db.ProjectionsModules.AnyAsync(ct)
            ? MetierException.Introuvable("MODULE_INTROUVABLE", "Module introuvable ou pas encore synchronisé : " + moduleId)
            : MetierException.Indisponible("PROJECTION_NON_PRETE", "Les données locales ne sont pas encore synchronisées.");
    }

    public Task<bool> EstAffecte(Guid professeurId, Guid moduleId, CancellationToken ct) =>
        db.ProjectionsDroits.AnyAsync(d => d.ProfesseurId == professeurId && d.ModuleId == moduleId && d.Actif, ct);
}

/// <summary>V2 : la demande part dans l'outbox, le résultat arrive par ai.results.</summary>
public class ServiceIaKafka(IPublication publication) : IServiceIa
{
    public Task Demander(DemandeGeneration d, object parametres, CancellationToken ct)
    {
        publication.Publier("ai.requests", "ContentGenerationRequested", d.Id, 0, new
        {
            type = d.Type, modelId = d.ModelId, demandeurId = d.DemandeurId, cibleId = d.ChapitreId ?? d.ModulePedagogiqueId, parametres
        });
        return Task.CompletedTask;
    }

    public Task Actualiser(DemandeGeneration demande, CancellationToken ct) => Task.CompletedTask;
}

/// <summary>Applique les événements reçus. Une version déjà dépassée est ignorée.</summary>
public class TraitementEvenements(BaseDonnees db) : ITraitement
{
    private record ModulePayload(string Intitule, Guid FiliereId, Guid FaculteId, string Statut);
    private record EnseignementPayload(Guid ModuleId, Guid ProfesseurId, string Statut);
    private record ResultatPayload(JsonElement? Contenu, string? ErreurCode, string? ErreurMessage);

    public IReadOnlyCollection<string> Topics => ["module.events", "enseignement.events", "ai.results"];

    public async Task Traiter(string topic, Evenement e, CancellationToken arret)
    {
        switch (topic)
        {
            case "module.events":
                var m = Lire<ModulePayload>(e);
                var pm = await db.ProjectionsModules.FindAsync([e.AggregateId], arret);
                if (pm is null)
                {
                    db.ProjectionsModules.Add(pm = new ProjectionModule { ModuleId = e.AggregateId, Intitule = m.Intitule, Version = -1 });
                }
                if (e.AggregateVersion > pm.Version)
                {
                    (pm.Intitule, pm.FiliereId, pm.FaculteId, pm.Actif, pm.Version) =
                        (m.Intitule, m.FiliereId, m.FaculteId, m.Statut == "ACTIF", e.AggregateVersion);
                }
                break;
            case "enseignement.events":
                var d = Lire<EnseignementPayload>(e);
                var pd = await db.ProjectionsDroits.FindAsync([e.AggregateId], arret);
                if (pd is null)
                {
                    db.ProjectionsDroits.Add(pd = new ProjectionDroit { EnseignementId = e.AggregateId, Version = -1 });
                }
                if (e.AggregateVersion > pd.Version)
                {
                    (pd.ModuleId, pd.ProfesseurId, pd.Actif, pd.Version) = (d.ModuleId, d.ProfesseurId, d.Statut == "ACTIVE", e.AggregateVersion);
                }
                break;
            case "ai.results":
                var demande = await db.Demandes.FindAsync([e.AggregateId], arret);
                if (demande is null || demande.Statut != StatutDemande.EN_ATTENTE)
                {
                    return; // tâche lancée directement dans ai-service, ou résultat déjà reçu
                }
                var r = Lire<ResultatPayload>(e);
                if (e.EventType == "ContentGenerationCompleted" && r.Contenu is { } contenu)
                {
                    Propositions.Recevoir(demande, contenu);
                }
                else
                {
                    Propositions.Echouer(demande, r.ErreurCode, r.ErreurMessage);
                }
                break;
        }
    }

    private static T Lire<T>(Evenement e) =>
        e.Payload.Deserialize<T>(Hebergement.Json) ?? throw new MessageInvalideException("Payload vide");
}

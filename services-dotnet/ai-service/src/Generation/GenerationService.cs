using System.ComponentModel.DataAnnotations;
using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Donnees;
using SmartFaculty.Ia.Fournisseurs;

namespace SmartFaculty.Ia.Generation;

/// <summary>Crée et consulte les tâches. L'exécution est faite en arrière-plan par <see cref="Executeur"/>.</summary>
public class GenerationService(BaseDonnees db, Secrets secrets, IConfiguration config)
{
    public async Task<GenerationJob> Creer(Guid id, string demandeur, DemandeGeneration d, Guid? precedent, CancellationToken ct)
    {
        var existant = await db.Jobs.FindAsync([id], ct);
        if (existant is not null)
        {
            // Même identifiant : c'est la même demande renvoyée (coupure réseau, message relu), pas une nouvelle tâche
            return existant.DemandeurId == demandeur ? existant
                : throw MetierException.Conflit("IDENTIFIANT_UTILISE", "Cet identifiant de tâche est déjà utilisé.");
        }
        Validator.ValidateObject(d.Parametres, new ValidationContext(d.Parametres), true);
        var modele = await db.Modeles.FindAsync([d.ModelId], ct);
        if (modele is null || !modele.Actif || !secrets.Disponible(modele))
        {
            throw MetierException.Conflit("MODELE_INDISPONIBLE", "Ce modèle n'est pas disponible.");
        }
        var quota = config.GetValue("IA_QUOTA_JOUR", 100);
        var depuis = DateTimeOffset.UtcNow.AddDays(-1);
        if (await db.Jobs.CountAsync(j => j.DemandeurId == demandeur && j.CreeLe > depuis, ct) >= quota)
        {
            throw new MetierException(429, "QUOTA_ATTEINT", $"Quota de {quota} générations par 24 heures atteint.");
        }
        var job = new GenerationJob
        {
            Id = id, CorrelationId = Correlation.Courant, DemandeurId = demandeur, CibleId = d.CibleId, Type = d.Type!.Value,
            ModeleId = modele.Id, Parametres = JsonSerializer.Serialize(d.Parametres, Hebergement.Json), JobPrecedentId = precedent,
            Statut = StatutJob.QUEUED
        };
        db.Jobs.Add(job);
        return job;
    }

    /// <summary>Chacun ne voit que ses propres tâches, sauf l'administrateur global.</summary>
    public async Task<GenerationJob> Trouver(Guid id, Utilisateur u, CancellationToken ct)
    {
        var j = await db.Jobs.Include(x => x.Resultat).FirstOrDefaultAsync(x => x.Id == id, ct);
        return j is not null && (j.DemandeurId == u.Id || u.EstAdminGlobal) ? j
            : throw MetierException.Introuvable("TACHE_INTROUVABLE", "Tâche introuvable : " + id);
    }
}

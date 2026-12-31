using System.Text.Json;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Donnees;
using SmartFaculty.Ia.Fournisseurs;

namespace SmartFaculty.Ia.Generation;

[ApiController]
[Route("api/ai")]
public class AiController(BaseDonnees db, GenerationService service, Utilisateur utilisateur, Secrets secrets) : ControllerBase
{
    /// <summary>Modèles configurés sur ce serveur. L'administrateur global voit aussi ceux qu'il a désactivés.</summary>
    [HttpGet("models")]
    public async Task<IEnumerable<ModeleReponse>> Modeles(CancellationToken ct)
    {
        ExigerAuteur();
        var tous = await db.Modeles.OrderBy(m => m.Nom).ToListAsync(ct);
        return tous.Where(secrets.Disponible).Where(m => m.Actif || utilisateur.EstAdminGlobal).Select(Vue);
    }

    [HttpPatch("models/{id}")]
    public async Task<ModeleReponse> ModifierModele(string id, ModeleModification r, CancellationToken ct)
    {
        Utilisateur.Exiger(utilisateur.EstAdminGlobal);
        var m = await db.Modeles.FindAsync([id], ct) ?? throw MetierException.Introuvable("MODELE_INTROUVABLE", "Modèle introuvable : " + id);
        m.Actif = r.Actif!.Value;
        m.Modele = string.IsNullOrWhiteSpace(r.Modele) ? m.Modele : r.Modele.Trim();
        await db.SaveChangesAsync(ct);
        return Vue(m);
    }

    /// <summary>Répond 202 aussitôt. L'en-tête Idempotency-Key (UUID) permet de renvoyer la même demande sans double appel.</summary>
    [HttpPost("generations")]
    public async Task<IActionResult> Generer(DemandeGeneration d, [FromHeader(Name = "Idempotency-Key")] Guid? cle, CancellationToken ct)
    {
        ExigerAuteur();
        return await Accepter(await service.Creer(cle ?? Guid.NewGuid(), utilisateur.Id, d, null, ct), ct);
    }

    [HttpGet("generations")]
    public async Task<IEnumerable<JobReponse>> Historique(CancellationToken ct)
    {
        ExigerAuteur();
        var moi = utilisateur.Id;
        var admin = utilisateur.EstAdminGlobal;
        return (await db.Jobs.Where(j => admin || j.DemandeurId == moi).OrderByDescending(j => j.CreeLe).Take(100).ToListAsync(ct))
            .Select(JobReponse.De);
    }

    [HttpGet("generations/{id:guid}")]
    public async Task<JobReponse> Consulter(Guid id, CancellationToken ct) => JobReponse.De(await service.Trouver(id, utilisateur, ct));

    [HttpGet("generations/{id:guid}/resultat")]
    public async Task<ResultatReponse> Resultat(Guid id, CancellationToken ct)
    {
        var j = await service.Trouver(id, utilisateur, ct);
        if (j.Statut != StatutJob.COMPLETED)
        {
            throw MetierException.Conflit("RESULTAT_ABSENT", "La tâche n'est pas terminée avec succès : " + j.Statut);
        }
        var r = j.Resultat!;
        return new ResultatReponse(j.Id, j.Type, JsonSerializer.Deserialize<JsonElement>(r.Contenu), r.TokensEntree, r.TokensSortie, r.LatenceMs, r.Cout);
    }

    /// <summary>Nouvelle tâche à partir d'une ancienne ; si elle avait réussi, son contenu sert de base à améliorer.</summary>
    [HttpPost("generations/{id:guid}/regeneration")]
    public async Task<IActionResult> Regenerer(Guid id, DemandeRegeneration d, CancellationToken ct)
    {
        var j = await service.Trouver(id, utilisateur, ct);
        if (j.Statut is StatutJob.QUEUED or StatutJob.RUNNING)
        {
            throw MetierException.Conflit("TACHE_EN_COURS", "Attendez la fin de la tâche avant de la relancer.");
        }
        var p = JsonSerializer.Deserialize<Parametres>(j.Parametres, Hebergement.Json)!;
        p = p with { Instructions = d.Instructions ?? p.Instructions, ContenuPrecedent = j.Resultat is { Valide: true } r ? r.Contenu : null };
        return await Accepter(await service.Creer(Guid.NewGuid(), utilisateur.Id,
            new DemandeGeneration(j.Type, d.ModelId ?? j.ModeleId, j.CibleId, p), j.Id, ct), ct);
    }

    private async Task<IActionResult> Accepter(GenerationJob j, CancellationToken ct)
    {
        await db.SaveChangesAsync(ct);
        return Accepted("/api/ai/generations/" + j.Id, JobReponse.De(j));
    }

    private void ExigerAuteur() => Utilisateur.Exiger(!utilisateur.A("ETUDIANT") || utilisateur.EstAdminGlobal);

    private ModeleReponse Vue(ModeleIa m) => new(m.Id, m.Nom, m.Fournisseur, m.Modele, m.Actif, m.Actif && secrets.Disponible(m));
}

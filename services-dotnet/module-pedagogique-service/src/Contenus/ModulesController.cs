using System.Text.Json;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Referentiel;

namespace SmartFaculty.Pedagogique.Contenus;

[ApiController]
[Route("api/modules-pedagogiques")]
[Tags("Modules pédagogiques")]
public class ModulesController(BaseDonnees db, Editeur editeur, IReferentiel referentiel, PublicationService publication, Utilisateur u)
    : ControllerBase
{
    /// <summary>Crée l'espace pédagogique d'un module du référentiel.</summary>
    [HttpPost]
    public async Task<IActionResult> Creer(ModuleCreation r, CancellationToken ct)
    {
        var info = await referentiel.Module(r.ModuleId!.Value, ct);
        Utilisateur.Exiger(await editeur.PeutEditer(info.ModuleId, info.FaculteId, info.FiliereId, ct));
        if (!info.Actif)
        {
            throw MetierException.Conflit("MODULE_INACTIF", "Le module est archivé dans le référentiel.");
        }
        if (await db.Modules.AnyAsync(m => m.ModuleId == info.ModuleId, ct))
        {
            throw MetierException.Conflit("DOUBLON", "Ce module a déjà un espace pédagogique.");
        }
        var m = new ModulePedagogique
        {
            Id = Guid.NewGuid(), ModuleId = info.ModuleId, FiliereId = info.FiliereId, FaculteId = info.FaculteId,
            Titre = string.IsNullOrWhiteSpace(r.Titre) ? info.Intitule : r.Titre, Description = r.Description, Niveau = r.Niveau
        };
        db.Modules.Add(m);
        await db.SaveChangesAsync(ct);
        return Created("/api/modules-pedagogiques/" + m.Id, ModuleResume.De(m));
    }

    /// <summary>Modules visibles : ceux du périmètre, et pour un étudiant uniquement ceux qui ont une version publiée.</summary>
    [HttpGet]
    public async Task<IEnumerable<ModuleResume>> Lister([FromQuery] Guid? moduleId, CancellationToken ct)
    {
        var (admin, etudiant, facultes, filieres) = (u.EstAdminGlobal, u.A("ETUDIANT"), u.Facultes, u.Filieres);
        var q = db.Modules.AsNoTracking().Where(m => moduleId == null || m.ModuleId == moduleId);
        if (!admin)
        {
            q = etudiant
                ? q.Where(m => filieres.Contains(m.FiliereId) && m.VersionPubliee > 0 && m.Statut != StatutContenu.ARCHIVE)
                : q.Where(m => facultes.Contains(m.FaculteId) || filieres.Contains(m.FiliereId));
        }
        return (await q.OrderBy(m => m.Titre).Take(200).ToListAsync(ct)).Select(ModuleResume.De);
    }

    /// <summary>Copie de travail complète, corrigés compris. Réservée à ceux qui peuvent la modifier.</summary>
    [HttpGet("{id:guid}")]
    public async Task<ModuleDetail> Consulter(Guid id, CancellationToken ct) => Vues.Detail(await editeur.Module(id, ct));

    [HttpPut("{id:guid}")]
    public async Task<ModuleResume> Modifier(Guid id, ModuleModification r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        (m.Titre, m.Description, m.Niveau) = (r.Titre, r.Description, r.Niveau);
        await editeur.Enregistrer(m, ct);
        return ModuleResume.De(m);
    }

    [HttpPost("{id:guid}/chapitres")]
    public async Task<IActionResult> AjouterChapitre(Guid id, ChapitreRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        var c = new Chapitre { Id = Guid.NewGuid(), Titre = r.Titre, Description = r.Description, Ordre = Editeur.OrdreSuivant(m.Chapitres) };
        m.Chapitres.Add(c);
        await editeur.Enregistrer(m, ct);
        return StatusCode(201, Vues.Chapitre(c));
    }

    [HttpPut("{id:guid}/chapitres/ordre")]
    public async Task<ModuleDetail> OrdonnerChapitres(Guid id, OrdreRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        Editeur.Reordonner(m.Chapitres, r.Ids);
        await editeur.Enregistrer(m, ct);
        return Vues.Detail(m);
    }

    [HttpPost("{id:guid}/objectifs")]
    public async Task<IActionResult> AjouterObjectif(Guid id, ObjectifRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        var o = new Objectif { Id = Guid.NewGuid(), Libelle = r.Libelle, Description = r.Description };
        m.Objectifs.Add(o);
        await editeur.Enregistrer(m, ct);
        return StatusCode(201, Vues.Objectif(o));
    }

    /// <summary>Prérequis du module entier : un concept, ou un autre module du référentiel.</summary>
    [HttpPost("{id:guid}/prerequis")]
    public async Task<IActionResult> AjouterPrerequis(Guid id, PrerequisRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        if (r.Cible == TypeCible.CHAPITRE || (r.Cible == TypeCible.MODULE) != r.CibleId.HasValue)
        {
            throw MetierException.Invalide("CIBLE_INVALIDE", "Un module exige un autre module (avec cibleId) ou un concept (sans cibleId).");
        }
        if (r.CibleId is { } cible)
        {
            await referentiel.Module(cible, ct); // doit exister
            var arcs = await (from p in db.Prerequis
                              join s in db.Modules on p.ModulePedagogiqueId equals s.Id
                              where p.Cible == TypeCible.MODULE && p.Obligatoire && p.CibleId != null
                              select new { s.ModuleId, Cible = p.CibleId!.Value }).ToListAsync(ct);
            if (r.Obligatoire && GraphePrerequis.CreeUnCycle(m.ModuleId, cible, arcs.Select(a => (a.ModuleId, a.Cible))))
            {
                throw MetierException.Conflit("CYCLE_PREREQUIS", "Ce prérequis créerait une dépendance circulaire entre modules.");
            }
        }
        var n = new Prerequis { Id = Guid.NewGuid(), Cible = r.Cible!.Value, CibleId = r.CibleId, Obligatoire = r.Obligatoire, Description = r.Description };
        m.Prerequis.Add(n);
        await editeur.Enregistrer(m, ct);
        return StatusCode(201, Vues.Prerequis(n));
    }

    [HttpPost("{id:guid}/ressources")]
    public async Task<IActionResult> AjouterRessource(Guid id, RessourceRequete r, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        var n = Elements.Ressource(r);
        m.Ressources.Add(n);
        await editeur.Enregistrer(m, ct);
        return StatusCode(201, Vues.Ressource(n));
    }

    /// <summary>BROUILLON vers EN_REVISION.</summary>
    [HttpPost("{id:guid}/soumission")]
    public async Task<ModuleResume> Soumettre(Guid id, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        PublicationService.Soumettre(m);
        await db.SaveChangesAsync(ct);
        return ModuleResume.De(m);
    }

    /// <summary>EN_REVISION vers PUBLIE. Refusé tant qu'un contenu généré par l'IA n'a pas été relu.</summary>
    [HttpPost("{id:guid}/publication")]
    public async Task<VersionVue> Publier(Guid id, CancellationToken ct)
    {
        var v = await publication.Publier(await editeur.Module(id, ct), ct);
        return new VersionVue(v.Version, v.Statut, v.AuteurId, v.Date);
    }

    [HttpPost("{id:guid}/archivage")]
    public async Task<ModuleResume> Archiver(Guid id, CancellationToken ct)
    {
        var m = await editeur.Module(id, ct);
        await publication.Archiver(m, ct);
        return ModuleResume.De(m);
    }

    [HttpGet("{id:guid}/versions")]
    public async Task<IEnumerable<VersionVue>> Versions(Guid id, CancellationToken ct)
    {
        await editeur.Module(id, ct);
        return await db.Versions.Where(v => v.ModulePedagogiqueId == id).OrderByDescending(v => v.Version)
            .Select(v => new VersionVue(v.Version, v.Statut, v.AuteurId, v.Date)).ToListAsync(ct);
    }

    /// <summary>Ce que voit l'étudiant : dernière version publiée, sans corrigé ni brouillon.</summary>
    [HttpGet("{id:guid}/version-publiee")]
    public async Task<VersionPubliee> Publiee(Guid id, CancellationToken ct)
    {
        var m = await db.Modules.AsNoTracking().FirstOrDefaultAsync(x => x.Id == id, ct);
        var v = m is null || !editeur.PeutLire(m) ? null
            : await db.Versions.AsNoTracking().FirstOrDefaultAsync(x => x.ModulePedagogiqueId == id && x.Statut == StatutContenu.PUBLIE, ct);
        // Même réponse si le module est absent, hors périmètre ou non publié : on ne révèle pas l'existence d'un brouillon
        return v is null ? throw MetierException.Introuvable("VERSION_PUBLIEE_ABSENTE", "Aucune version publiée accessible.")
            : new VersionPubliee(v.Version, v.Date, JsonSerializer.Deserialize<JsonElement>(v.ContenuPublic));
    }
}

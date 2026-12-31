using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Contenus;

internal static class Elements
{
    public static Ressource Ressource(RessourceRequete r) =>
        // Uniquement http(s) : une adresse "javascript:" s'exécuterait au clic dans le navigateur
        Uri.TryCreate(r.Url, UriKind.Absolute, out var url) && url.Scheme is "http" or "https"
            ? new Ressource { Id = Guid.NewGuid(), Type = r.Type, Titre = r.Titre, Url = r.Url, ActiviteId = r.ActiviteId }
            : throw MetierException.Invalide("URL_INVALIDE", "L'adresse doit commencer par http:// ou https://.");
}

/// <summary>Chapitres, sections et activités. Modifier un contenu généré vaut relecture.</summary>
[ApiController]
[Route("api")]
[Tags("Chapitres, sections et activités")]
public class ContenusController(BaseDonnees db, Editeur editeur) : ControllerBase
{
    // ---------- Chapitres ----------
    [HttpPut("chapitres/{id:guid}")]
    public async Task<ChapitreVue> ModifierChapitre(Guid id, ChapitreRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        (c.Titre, c.Description, c.AReviser) = (r.Titre, r.Description, false);
        await editeur.Enregistrer(c.Module, ct);
        return Vues.Chapitre(c);
    }

    [HttpDelete("chapitres/{id:guid}")]
    public async Task<IActionResult> SupprimerChapitre(Guid id, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        if (await db.Prerequis.AnyAsync(p => p.Cible == TypeCible.CHAPITRE && p.CibleId == id && p.ChapitreId != id, ct))
        {
            throw MetierException.Conflit("CHAPITRE_REQUIS", "Ce chapitre est le prérequis d'un autre.");
        }
        db.Chapitres.Remove(c);
        await editeur.Enregistrer(c.Module, ct);
        return NoContent();
    }

    /// <summary>Marque le chapitre généré comme relu, sans le modifier.</summary>
    [HttpPatch("chapitres/{id:guid}/revision")]
    public async Task<ChapitreVue> ReviserChapitre(Guid id, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        await editeur.Relire(c.Module, c, ct);
        return Vues.Chapitre(c);
    }

    // ---------- Sections ----------
    [HttpPost("chapitres/{id:guid}/sections")]
    public async Task<IActionResult> AjouterSection(Guid id, SectionRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        var s = new Section { Id = Guid.NewGuid(), Titre = r.Titre, Texte = r.Contenu ?? "", Ordre = Editeur.OrdreSuivant(c.Sections) };
        c.Sections.Add(s);
        await editeur.Enregistrer(c.Module, ct);
        return StatusCode(201, Vues.Section(s));
    }

    [HttpPut("chapitres/{id:guid}/sections/ordre")]
    public async Task<ChapitreVue> OrdonnerSections(Guid id, OrdreRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        Editeur.Reordonner(c.Sections, r.Ids);
        await editeur.Enregistrer(c.Module, ct);
        return Vues.Chapitre(c);
    }

    [HttpPut("sections/{id:guid}")]
    public async Task<SectionVue> ModifierSection(Guid id, SectionRequete r, CancellationToken ct)
    {
        var (c, s) = await editeur.Section(id, ct);
        (s.Titre, s.Texte, s.AReviser) = (r.Titre, r.Contenu ?? "", false);
        await editeur.Enregistrer(c.Module, ct);
        return Vues.Section(s);
    }

    [HttpPatch("sections/{id:guid}/revision")]
    public async Task<SectionVue> ReviserSection(Guid id, CancellationToken ct)
    {
        var (c, s) = await editeur.Section(id, ct);
        await editeur.Relire(c.Module, s, ct);
        return Vues.Section(s);
    }

    [HttpDelete("sections/{id:guid}")]
    public async Task<IActionResult> SupprimerSection(Guid id, CancellationToken ct)
    {
        var (c, s) = await editeur.Section(id, ct);
        db.Sections.Remove(s);
        await editeur.Enregistrer(c.Module, ct);
        return NoContent();
    }

    // ---------- Activités ----------
    [HttpPost("chapitres/{id:guid}/activites")]
    public async Task<IActionResult> AjouterActivite(Guid id, ActiviteRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        var a = new Activite { Id = Guid.NewGuid(), Titre = r.Titre, Ordre = Editeur.OrdreSuivant(c.Activites) };
        Remplir(a, r);
        c.Activites.Add(a);
        await editeur.Enregistrer(c.Module, ct);
        return StatusCode(201, Vues.Activite(a));
    }

    [HttpPut("chapitres/{id:guid}/activites/ordre")]
    public async Task<ChapitreVue> OrdonnerActivites(Guid id, OrdreRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        Editeur.Reordonner(c.Activites, r.Ids);
        await editeur.Enregistrer(c.Module, ct);
        return Vues.Chapitre(c);
    }

    [HttpPut("activites/{id:guid}")]
    public async Task<ActiviteVue> ModifierActivite(Guid id, ActiviteRequete r, CancellationToken ct)
    {
        var (c, a) = await editeur.Activite(id, ct);
        Remplir(a, r);
        await editeur.Relire(c.Module, a, ct);
        return Vues.Activite(a);
    }

    [HttpPatch("activites/{id:guid}/revision")]
    public async Task<ActiviteVue> ReviserActivite(Guid id, CancellationToken ct)
    {
        var (c, a) = await editeur.Activite(id, ct);
        await editeur.Relire(c.Module, a, ct);
        return Vues.Activite(a);
    }

    [HttpDelete("activites/{id:guid}")]
    public async Task<IActionResult> SupprimerActivite(Guid id, CancellationToken ct)
    {
        var (c, a) = await editeur.Activite(id, ct);
        db.Activites.Remove(a);
        await editeur.Enregistrer(c.Module, ct);
        return NoContent();
    }

    // ---------- Prérequis, objectifs, ressources ----------
    /// <summary>Prérequis d'un chapitre : un autre chapitre du même module, un module, ou un concept.</summary>
    [HttpPost("chapitres/{id:guid}/prerequis")]
    public async Task<IActionResult> AjouterPrerequis(Guid id, PrerequisRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        if ((r.Cible == TypeCible.CONCEPT) == r.CibleId.HasValue
            || (r.Cible == TypeCible.CHAPITRE && c.Module.Chapitres.All(x => x.Id != r.CibleId)))
        {
            throw MetierException.Invalide("CIBLE_INVALIDE", "Indiquez un chapitre du même module, un module, ou un concept sans cibleId.");
        }
        var arcs = c.Module.Chapitres.SelectMany(x => x.Prerequis.Where(p => p.Cible == TypeCible.CHAPITRE && p.Obligatoire)
            .Select(p => (x.Id, p.CibleId!.Value)));
        if (r is { Cible: TypeCible.CHAPITRE, Obligatoire: true } && GraphePrerequis.CreeUnCycle(id, r.CibleId!.Value, arcs))
        {
            throw MetierException.Conflit("CYCLE_PREREQUIS", "Ce prérequis créerait une dépendance circulaire entre chapitres.");
        }
        var n = new Prerequis { Id = Guid.NewGuid(), Cible = r.Cible!.Value, CibleId = r.CibleId, Obligatoire = r.Obligatoire, Description = r.Description };
        c.Prerequis.Add(n);
        await editeur.Enregistrer(c.Module, ct);
        return StatusCode(201, Vues.Prerequis(n));
    }

    [HttpDelete("prerequis/{id:guid}")]
    public Task<IActionResult> SupprimerPrerequis(Guid id, CancellationToken ct) =>
        Supprimer(db.Prerequis, id, p => (p.ModulePedagogiqueId, p.ChapitreId), ct);

    [HttpPost("chapitres/{id:guid}/objectifs")]
    public async Task<IActionResult> AjouterObjectif(Guid id, ObjectifRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        var o = new Objectif { Id = Guid.NewGuid(), Libelle = r.Libelle, Description = r.Description };
        c.Objectifs.Add(o);
        await editeur.Enregistrer(c.Module, ct);
        return StatusCode(201, Vues.Objectif(o));
    }

    [HttpDelete("objectifs/{id:guid}")]
    public Task<IActionResult> SupprimerObjectif(Guid id, CancellationToken ct) =>
        Supprimer(db.Objectifs, id, o => (o.ModulePedagogiqueId, o.ChapitreId), ct);

    [HttpPost("chapitres/{id:guid}/ressources")]
    public async Task<IActionResult> AjouterRessource(Guid id, RessourceRequete r, CancellationToken ct)
    {
        var c = await editeur.Chapitre(id, ct);
        if (r.ActiviteId is { } a && c.Activites.All(x => x.Id != a))
        {
            throw MetierException.Invalide("CIBLE_INVALIDE", "Cette activité n'appartient pas au chapitre.");
        }
        var n = Elements.Ressource(r);
        c.Ressources.Add(n);
        await editeur.Enregistrer(c.Module, ct);
        return StatusCode(201, Vues.Ressource(n));
    }

    [HttpDelete("ressources/{id:guid}")]
    public Task<IActionResult> SupprimerRessource(Guid id, CancellationToken ct) =>
        Supprimer(db.Ressources, id, r => (r.ModulePedagogiqueId, r.ChapitreId), ct);

    private async Task<IActionResult> Supprimer<T>(DbSet<T> table, Guid id, Func<T, (Guid? Module, Guid? Chapitre)> rattachement,
        CancellationToken ct) where T : class
    {
        var e = await table.FindAsync([id], ct) ?? throw MetierException.Introuvable("ELEMENT_INTROUVABLE", "Élément introuvable : " + id);
        var (module, chapitre) = rattachement(e);
        var m = chapitre is { } c ? (await editeur.Chapitre(c, ct)).Module : await editeur.Module(module!.Value, ct);
        table.Remove(e);
        await editeur.Enregistrer(m, ct);
        return NoContent();
    }

    private static void Remplir(Activite a, ActiviteRequete r) =>
        (a.Type, a.Titre, a.Consigne, a.Texte, a.Corrige, a.DureeMinutes) =
            (r.Type!.Value, r.Titre, r.Consigne, r.Contenu ?? "", r.Corrige, r.DureeMinutes);
}

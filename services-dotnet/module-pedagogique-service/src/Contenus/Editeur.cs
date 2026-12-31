using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Referentiel;

namespace SmartFaculty.Pedagogique.Contenus;

/// <summary>Chargement des contenus avec contrôle des droits. Toute modification passe par ici.</summary>
public class Editeur(BaseDonnees db, IReferentiel referentiel, Utilisateur u)
{
    /// <summary>Édition : responsable du périmètre, ou enseignant affecté à CE module.</summary>
    public async Task<bool> PeutEditer(Guid moduleId, Guid faculteId, Guid filiereId, CancellationToken ct) =>
        u.Gere(faculteId, filiereId)
        || (u.A("ENSEIGNANT") && u.ProfesseurId is { } p && await referentiel.EstAffecte(p, moduleId, ct));

    /// <summary>Lecture de la version publiée : même faculté, et même filière pour un étudiant.</summary>
    public bool PeutLire(ModulePedagogique m) => u.EstAdminGlobal
        || (u.A("ETUDIANT") ? u.Filieres.Contains(m.FiliereId) : u.Facultes.Contains(m.FaculteId) || u.Filieres.Contains(m.FiliereId));

    public async Task<ModulePedagogique> Module(Guid id, CancellationToken ct)
    {
        var m = await db.Modules.Include(x => x.Objectifs).Include(x => x.Prerequis).Include(x => x.Ressources)
            .Include(x => x.Chapitres).ThenInclude(c => c.Sections)
            .Include(x => x.Chapitres).ThenInclude(c => c.Activites)
            .Include(x => x.Chapitres).ThenInclude(c => c.Objectifs)
            .Include(x => x.Chapitres).ThenInclude(c => c.Prerequis)
            .Include(x => x.Chapitres).ThenInclude(c => c.Ressources)
            .AsSplitQuery().FirstOrDefaultAsync(x => x.Id == id, ct)
            ?? throw MetierException.Introuvable("MODULE_PEDAGOGIQUE_INTROUVABLE", "Module pédagogique introuvable : " + id);
        Utilisateur.Exiger(await PeutEditer(m.ModuleId, m.FaculteId, m.FiliereId, ct));
        return m;
    }

    public async Task<Chapitre> Chapitre(Guid id, CancellationToken ct)
    {
        var moduleId = await db.Chapitres.Where(c => c.Id == id).Select(c => (Guid?)c.ModulePedagogiqueId).FirstOrDefaultAsync(ct)
            ?? throw MetierException.Introuvable("CHAPITRE_INTROUVABLE", "Chapitre introuvable : " + id);
        return (await Module(moduleId, ct)).Chapitres.Single(c => c.Id == id);
    }

    public async Task<(Chapitre Chapitre, Section Section)> Section(Guid id, CancellationToken ct)
    {
        var chapitre = await db.Sections.Where(s => s.Id == id).Select(s => (Guid?)s.ChapitreId).FirstOrDefaultAsync(ct)
            ?? throw MetierException.Introuvable("SECTION_INTROUVABLE", "Section introuvable : " + id);
        var c = await Chapitre(chapitre, ct);
        return (c, c.Sections.Single(s => s.Id == id));
    }

    public async Task<(Chapitre Chapitre, Activite Activite)> Activite(Guid id, CancellationToken ct)
    {
        var chapitre = await db.Activites.Where(a => a.Id == id).Select(a => (Guid?)a.ChapitreId).FirstOrDefaultAsync(ct)
            ?? throw MetierException.Introuvable("ACTIVITE_INTROUVABLE", "Activité introuvable : " + id);
        var c = await Chapitre(chapitre, ct);
        return (c, c.Activites.Single(a => a.Id == id));
    }

    /// <summary>Toute modification ramène la copie de travail en brouillon ; la version publiée ne bouge pas.</summary>
    public async Task Enregistrer(ModulePedagogique m, CancellationToken ct)
    {
        RefuserArchive(m);
        m.Statut = StatutContenu.BROUILLON;
        m.ModifieLe = DateTimeOffset.UtcNow;
        await db.SaveChangesAsync(ct);
    }

    /// <summary>Relire ne change pas le texte : le module reste en révision, prêt à être publié.</summary>
    public async Task Relire(ModulePedagogique m, Contenu contenu, CancellationToken ct)
    {
        RefuserArchive(m);
        contenu.AReviser = false;
        await db.SaveChangesAsync(ct);
    }

    private static void RefuserArchive(ModulePedagogique m)
    {
        if (m.Statut == StatutContenu.ARCHIVE)
        {
            throw MetierException.Conflit("MODULE_ARCHIVE", "Ce module pédagogique est archivé.");
        }
    }

    public static int OrdreSuivant(IEnumerable<Contenu> contenus) => contenus.Select(c => c.Ordre).DefaultIfEmpty(0).Max() + 1;

    public static void Reordonner(IReadOnlyCollection<Contenu> contenus, List<Guid> ids)
    {
        if (ids.Count != contenus.Count || !ids.ToHashSet().SetEquals(contenus.Select(c => c.Id)))
        {
            throw MetierException.Invalide("ORDRE_INCOMPLET", "La liste doit contenir exactement tous les éléments, une seule fois.");
        }
        foreach (var c in contenus)
        {
            c.Ordre = ids.IndexOf(c.Id) + 1;
        }
    }
}

using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Evenements;

namespace SmartFaculty.Pedagogique.Contenus;

/// <summary>Cycle BROUILLON, EN_REVISION, PUBLIE, ARCHIVE. Rien n'est publié sans une action humaine explicite.</summary>
public class PublicationService(BaseDonnees db, IPublication publication, Utilisateur u)
{
    public static void Soumettre(ModulePedagogique m)
    {
        Exiger(m, StatutContenu.BROUILLON);
        if (m.Chapitres.Count == 0)
        {
            throw MetierException.Conflit("MODULE_VIDE", "Ajoutez au moins un chapitre avant de demander la révision.");
        }
        m.Statut = StatutContenu.EN_REVISION;
    }

    public async Task<VersionContenu> Publier(ModulePedagogique m, CancellationToken ct)
    {
        Exiger(m, StatutContenu.EN_REVISION);
        var detail = Vues.Detail(m);
        if (detail.ElementsAReviser > 0)
        {
            throw MetierException.Conflit("REVISION_INCOMPLETE", $"{detail.ElementsAReviser} contenu(s) généré(s) par l'IA n'ont pas encore été relus.");
        }
        foreach (var ancienne in await db.Versions.Where(v => v.ModulePedagogiqueId == m.Id && v.Statut == StatutContenu.PUBLIE).ToListAsync(ct))
        {
            ancienne.Statut = StatutContenu.ARCHIVE;
        }
        m.VersionPubliee++;
        m.Statut = StatutContenu.PUBLIE;
        var version = new VersionContenu
        {
            Id = Guid.NewGuid(), ModulePedagogiqueId = m.Id, Version = m.VersionPubliee, Statut = StatutContenu.PUBLIE, AuteurId = u.Id,
            ContenuPublic = JsonSerializer.Serialize(SansCorrige(detail with { Module = ModuleResume.De(m) }), Hebergement.Json),
            Corriges = JsonSerializer.Serialize(m.Chapitres.SelectMany(c => c.Activites).Where(a => a.Corrige is not null)
                .ToDictionary(a => a.Id, a => a.Corrige), Hebergement.Json)
        };
        db.Versions.Add(version);
        publication.Publier("pedagogique.events", "ModuleContentPublished", m.Id, version.Version, new
        {
            moduleId = m.ModuleId, filiereId = m.FiliereId, faculteId = m.FaculteId, titre = m.Titre, version = version.Version
        });
        await db.SaveChangesAsync(ct); // version, statut et événement dans la même transaction
        return version;
    }

    public async Task Archiver(ModulePedagogique m, CancellationToken ct)
    {
        m.Statut = StatutContenu.ARCHIVE;
        foreach (var v in await db.Versions.Where(v => v.ModulePedagogiqueId == m.Id && v.Statut == StatutContenu.PUBLIE).ToListAsync(ct))
        {
            v.Statut = StatutContenu.ARCHIVE; // les étudiants n'y ont plus accès
        }
        await db.SaveChangesAsync(ct);
    }

    public static ModuleDetail SansCorrige(ModuleDetail d) => d with
    {
        Chapitres = d.Chapitres.Select(c => c with { Activites = c.Activites.Select(a => a with { Corrige = null }).ToList() }).ToList()
    };

    private static void Exiger(ModulePedagogique m, StatutContenu attendu)
    {
        if (m.Statut != attendu)
        {
            throw MetierException.Conflit("TRANSITION_INTERDITE", $"Action impossible depuis le statut {m.Statut} (attendu : {attendu}).");
        }
    }
}

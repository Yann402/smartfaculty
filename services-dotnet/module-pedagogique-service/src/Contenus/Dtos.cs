using System.ComponentModel.DataAnnotations;
using System.Text.Json;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Contenus;

// ---------- Requêtes ----------
public record ModuleCreation([Required] Guid? ModuleId, [MaxLength(200)] string? Titre,
    [MaxLength(5000)] string? Description, [MaxLength(60)] string? Niveau);
public record ModuleModification([Required, MaxLength(200)] string Titre, [MaxLength(5000)] string? Description,
    [MaxLength(60)] string? Niveau);
public record ChapitreRequete([Required, MaxLength(200)] string Titre, [MaxLength(5000)] string? Description);
public record SectionRequete([Required, MaxLength(200)] string Titre, [MaxLength(100000)] string? Contenu);
public record ActiviteRequete([Required] TypeActivite? Type, [Required, MaxLength(200)] string Titre,
    [MaxLength(20000)] string? Consigne, [MaxLength(100000)] string? Contenu,
    [MaxLength(100000)] string? Corrige, [Range(1, 60000)] int? DureeMinutes);
public record OrdreRequete([Required] List<Guid> Ids);
public record PrerequisRequete([Required] TypeCible? Cible, Guid? CibleId, bool Obligatoire,
    [Required, MaxLength(1000)] string Description);
public record ObjectifRequete([Required, MaxLength(300)] string Libelle, [MaxLength(2000)] string? Description);
public record RessourceRequete([Required, MaxLength(40)] string Type, [Required, MaxLength(200)] string Titre,
    [Required, MaxLength(2000)] string Url, Guid? ActiviteId);
public record GenerationRequete([Required] TypeGeneration? Type, [Required] string ModelId, Guid? ChapitreId,
    [RegularExpression("fr|en|ar")] string? Langue, [Range(1, 500)] int? VolumeHoraire,
    [MaxLength(20)] List<string>? Objectifs, [MaxLength(20)] List<string>? Prerequis,
    [MaxLength(2000)] string? Instructions, Guid? AmeliorerId);
/// <summary>Contenu : la proposition éventuellement corrigée par l'enseignant ; absent, on prend celle de l'IA.</summary>
public record ApplicationRequete(JsonElement? Contenu);

// ---------- Réponses ----------
public record ModuleResume(Guid Id, Guid ModuleId, string Titre, string? Description, string? Niveau, StatutContenu Statut,
    int VersionPubliee, Guid FiliereId, Guid FaculteId, DateTimeOffset ModifieLe)
{
    public static ModuleResume De(ModulePedagogique m) => new(m.Id, m.ModuleId, m.Titre, m.Description, m.Niveau, m.Statut,
        m.VersionPubliee, m.FiliereId, m.FaculteId, m.ModifieLe);
}
public record ModuleDetail(ModuleResume Module, int ElementsAReviser, List<ChapitreVue> Chapitres, List<ObjectifVue> Objectifs,
    List<PrerequisVue> Prerequis, List<RessourceVue> Ressources);
public record ChapitreVue(Guid Id, string Titre, string? Description, int Ordre, bool GenereParIa, bool AReviser, List<SectionVue> Sections,
    List<ActiviteVue> Activites, List<ObjectifVue> Objectifs, List<PrerequisVue> Prerequis, List<RessourceVue> Ressources);
public record SectionVue(Guid Id, string Titre, string Contenu, int Ordre, bool GenereParIa, bool AReviser);
public record ActiviteVue(Guid Id, TypeActivite Type, string Titre, string? Consigne, string Contenu, string? Corrige, int? DureeMinutes,
    int Ordre, bool GenereParIa, bool AReviser);
public record ObjectifVue(Guid Id, string Libelle, string? Description);
public record PrerequisVue(Guid Id, TypeCible Cible, Guid? CibleId, bool Obligatoire, string Description);
public record RessourceVue(Guid Id, string Type, string Titre, string Url, Guid? ActiviteId);
public record VersionVue(int Version, StatutContenu Statut, string AuteurId, DateTimeOffset Date);
public record VersionPubliee(int Version, DateTimeOffset Date, JsonElement Contenu);
public record DemandeVue(Guid Id, TypeGeneration Type, Guid? ChapitreId, string ModelId, StatutDemande Statut, JsonElement? Proposition,
    string? ErreurCode, string? ErreurMessage, DateTimeOffset CreeLe, DateTimeOffset? TermineLe)
{
    public static DemandeVue De(DemandeGeneration d) => new(d.Id, d.Type, d.ChapitreId, d.ModelId, d.Statut,
        d.Proposition is null ? null : JsonSerializer.Deserialize<JsonElement>(d.Proposition), d.ErreurCode, d.ErreurMessage, d.CreeLe, d.TermineLe);
}

public static class Vues
{
    public static ModuleDetail Detail(ModulePedagogique m)
    {
        var contenus = m.Chapitres.Cast<Contenu>().Concat(m.Chapitres.SelectMany(c => c.Sections)).Concat(m.Chapitres.SelectMany(c => c.Activites));
        return new ModuleDetail(ModuleResume.De(m), contenus.Count(c => c.AReviser),
            m.Chapitres.OrderBy(c => c.Ordre).Select(Chapitre).ToList(), m.Objectifs.Select(Objectif).ToList(),
            m.Prerequis.Select(Prerequis).ToList(), m.Ressources.Select(Ressource).ToList());
    }

    public static ChapitreVue Chapitre(Chapitre c) => new(c.Id, c.Titre, c.Description, c.Ordre, c.GenereParIa, c.AReviser,
        c.Sections.OrderBy(s => s.Ordre).Select(Section).ToList(), c.Activites.OrderBy(a => a.Ordre).Select(Activite).ToList(),
        c.Objectifs.Select(Objectif).ToList(), c.Prerequis.Select(Prerequis).ToList(), c.Ressources.Select(Ressource).ToList());

    public static SectionVue Section(Section s) => new(s.Id, s.Titre, s.Texte, s.Ordre, s.GenereParIa, s.AReviser);
    public static ActiviteVue Activite(Activite a) => new(a.Id, a.Type, a.Titre, a.Consigne, a.Texte, a.Corrige, a.DureeMinutes, a.Ordre,
        a.GenereParIa, a.AReviser);
    public static ObjectifVue Objectif(Objectif o) => new(o.Id, o.Libelle, o.Description);
    public static PrerequisVue Prerequis(Prerequis p) => new(p.Id, p.Cible, p.CibleId, p.Obligatoire, p.Description);
    public static RessourceVue Ressource(Ressource r) => new(r.Id, r.Type, r.Titre, r.Url, r.ActiviteId);
}

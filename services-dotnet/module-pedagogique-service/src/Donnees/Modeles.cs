namespace SmartFaculty.Pedagogique.Donnees;

public enum StatutContenu { BROUILLON, EN_REVISION, PUBLIE, ARCHIVE }

public enum TypeActivite { COURS, TD, TP, QUIZ, EXERCICES, ETUDE_DE_CAS, PROJET }

public enum TypeCible { CHAPITRE, MODULE, CONCEPT }

public enum StatutDemande { EN_ATTENTE, TERMINEE, ECHOUEE, APPLIQUEE }

public enum TypeGeneration
{
    CHAPTER_PLAN, COURSE, SUMMARY, EXAMPLES, TD, TP, EXERCISES, CASE_STUDY, PROJECT, QUIZ, OBJECTIVES, PREREQUISITES
}

/// <summary>Racine : l'espace pédagogique d'un module du référentiel. ModuleId vient de filiere-service.</summary>
public class ModulePedagogique
{
    public Guid Id { get; init; }
    public Guid ModuleId { get; init; }
    public Guid FiliereId { get; init; }
    public Guid FaculteId { get; init; }
    public required string Titre { get; set; }
    public string? Description { get; set; }
    public string? Niveau { get; set; }
    /// <summary>Statut de la copie de travail. La dernière version publiée reste visible pendant qu'on la modifie.</summary>
    public StatutContenu Statut { get; set; }
    /// <summary>Numéro de la dernière version publiée, 0 si aucune.</summary>
    public int VersionPubliee { get; set; }
    public DateTimeOffset CreeLe { get; init; } = DateTimeOffset.UtcNow;
    public DateTimeOffset ModifieLe { get; set; } = DateTimeOffset.UtcNow;
    public List<Chapitre> Chapitres { get; } = [];
    public List<Objectif> Objectifs { get; } = [];
    public List<Prerequis> Prerequis { get; } = [];
    public List<Ressource> Ressources { get; } = [];
}

/// <summary>Un contenu produit par l'IA reste "à réviser" tant qu'un humain ne l'a pas relu : la publication est alors refusée.</summary>
public abstract class Contenu
{
    public Guid Id { get; init; }
    public required string Titre { get; set; }
    public int Ordre { get; set; }
    public bool GenereParIa { get; init; }
    public bool AReviser { get; set; }
}

public class Chapitre : Contenu
{
    public Guid ModulePedagogiqueId { get; init; }
    public ModulePedagogique Module { get; init; } = null!;
    public string? Description { get; set; }
    public List<Section> Sections { get; } = [];
    public List<Activite> Activites { get; } = [];
    public List<Objectif> Objectifs { get; } = [];
    public List<Prerequis> Prerequis { get; } = [];
    public List<Ressource> Ressources { get; } = [];
}

public class Section : Contenu
{
    public Guid ChapitreId { get; init; }
    public Chapitre Chapitre { get; init; } = null!;
    /// <summary>Markdown.</summary>
    public string Texte { get; set; } = "";
}

public class Activite : Contenu
{
    public Guid ChapitreId { get; init; }
    public Chapitre Chapitre { get; init; } = null!;
    public TypeActivite Type { get; set; }
    public string? Consigne { get; set; }
    public string Texte { get; set; } = "";
    /// <summary>Réservé aux enseignants : absent de la version destinée aux étudiants.</summary>
    public string? Corrige { get; set; }
    public int? DureeMinutes { get; set; }
}

public class Prerequis
{
    public Guid Id { get; init; }
    public Guid? ModulePedagogiqueId { get; init; }
    public Guid? ChapitreId { get; init; }
    public TypeCible Cible { get; init; }
    /// <summary>Chapitre ou module (référentiel) visé ; null pour un simple concept.</summary>
    public Guid? CibleId { get; init; }
    public bool Obligatoire { get; init; }
    public required string Description { get; init; }
}

public class Objectif
{
    public Guid Id { get; init; }
    public Guid? ModulePedagogiqueId { get; init; }
    public Guid? ChapitreId { get; init; }
    public required string Libelle { get; init; }
    public string? Description { get; init; }
}

public class Ressource
{
    public Guid Id { get; init; }
    public Guid? ModulePedagogiqueId { get; init; }
    public Guid? ChapitreId { get; init; }
    public Guid? ActiviteId { get; init; }
    public required string Type { get; init; }
    public required string Titre { get; init; }
    public required string Url { get; init; }
}

/// <summary>Photo immuable du contenu au moment de la publication.</summary>
public class VersionContenu
{
    public Guid Id { get; init; }
    public Guid ModulePedagogiqueId { get; init; }
    public int Version { get; init; }
    public StatutContenu Statut { get; set; }
    public required string AuteurId { get; init; }
    public DateTimeOffset Date { get; init; } = DateTimeOffset.UtcNow;
    /// <summary>Ce que voit l'étudiant. Les corrigés sont stockés à part : une erreur d'affichage ne peut pas les révéler.</summary>
    public required string ContenuPublic { get; init; }
    public required string Corriges { get; init; }
}

public class DemandeGeneration
{
    /// <summary>Sert aussi d'identifiant de tâche dans ai-service.</summary>
    public Guid Id { get; init; }
    public Guid ModulePedagogiqueId { get; init; }
    public Guid? ChapitreId { get; init; }
    public required string DemandeurId { get; init; }
    public TypeGeneration Type { get; init; }
    public required string ModelId { get; init; }
    public StatutDemande Statut { get; set; }
    /// <summary>Proposition de l'IA, enregistrée comme brouillon séparé tant que l'enseignant ne l'a pas insérée.</summary>
    public string? Proposition { get; set; }
    public string? ErreurCode { get; set; }
    public string? ErreurMessage { get; set; }
    public DateTimeOffset CreeLe { get; init; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? TermineLe { get; set; }
}

// ---------- Projections (V2) ----------

public class ProjectionModule
{
    public Guid ModuleId { get; init; }
    public required string Intitule { get; set; }
    public Guid FiliereId { get; set; }
    public Guid FaculteId { get; set; }
    public bool Actif { get; set; }
    public long Version { get; set; }
}

public class ProjectionDroit
{
    public Guid EnseignementId { get; init; }
    public Guid ModuleId { get; set; }
    public Guid ProfesseurId { get; set; }
    public bool Actif { get; set; }
    public long Version { get; set; }
}

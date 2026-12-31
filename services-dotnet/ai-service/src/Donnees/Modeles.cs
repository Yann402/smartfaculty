namespace SmartFaculty.Ia.Donnees;

public enum TypeFournisseur { SIMULE, OPENAI, GEMINI, OLLAMA }

public enum StatutJob { QUEUED, RUNNING, COMPLETED, FAILED }

public enum TypeGeneration
{
    CHAPTER_PLAN, COURSE, SUMMARY, EXAMPLES, TD, TP, EXERCISES, CASE_STUDY, PROJECT, QUIZ, OBJECTIVES, PREREQUISITES
}

/// <summary>Modèle proposé aux enseignants. L'adresse et le nom du secret viennent de la configuration, jamais de l'API.</summary>
public class ModeleIa
{
    public required string Id { get; init; }
    public required string Nom { get; set; }
    public TypeFournisseur Fournisseur { get; set; }
    public required string Endpoint { get; set; }
    public required string Modele { get; set; }
    public bool Actif { get; set; }
    /// <summary>Nom de la variable d'environnement nécessaire (clé ou adresse), jamais sa valeur.</summary>
    public string? ReferenceSecret { get; set; }
    public int MaxTokens { get; set; } = 8000;
}

/// <summary>Un prompt n'est jamais modifié : on ajoute une version. Chaque tâche garde la version qu'elle a utilisée.</summary>
public class PromptTemplate
{
    public Guid Id { get; init; }
    public TypeGeneration Type { get; init; }
    public int Version { get; init; }
    public required string Template { get; init; }
    /// <summary>Fichier du schéma JSON attendu en sortie (dossier Schemas).</summary>
    public required string Schema { get; init; }
    public bool Actif { get; set; }
}

public class GenerationJob
{
    /// <summary>Choisi par le demandeur : la même demande envoyée deux fois ne crée qu'une tâche, donc un seul appel facturable.</summary>
    public Guid Id { get; init; }
    public required string CorrelationId { get; init; }
    public required string DemandeurId { get; init; }
    public Guid? CibleId { get; init; }
    public TypeGeneration Type { get; init; }
    public required string ModeleId { get; init; }
    public required string Parametres { get; init; }
    public Guid? JobPrecedentId { get; init; }
    public int? PromptVersion { get; set; }
    public StatutJob Statut { get; set; }
    public string? ErreurCode { get; set; }
    public string? ErreurMessage { get; set; }
    public DateTimeOffset CreeLe { get; init; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? DemarreLe { get; set; }
    public DateTimeOffset? TermineLe { get; set; }
    public ResultatGeneration? Resultat { get; set; }
}

public class ResultatGeneration
{
    public Guid JobId { get; init; }
    public required string Contenu { get; init; }
    /// <summary>Faux si la sortie ne respecte pas le schéma : elle est conservée pour diagnostic mais jamais proposée.</summary>
    public bool Valide { get; init; }
    public int? TokensEntree { get; init; }
    public int? TokensSortie { get; init; }
    public long LatenceMs { get; init; }
    public decimal? Cout { get; init; }
}

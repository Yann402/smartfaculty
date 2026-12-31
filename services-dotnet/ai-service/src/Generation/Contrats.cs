using System.ComponentModel.DataAnnotations;
using System.Text.Json;
using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Generation;

/// <summary>Aucune donnée personnelle : ni nom d'enseignant ni identifiant n'est transmis au fournisseur.</summary>
public record Parametres
{
    [Required, MaxLength(200)] public string Sujet { get; init; } = "";
    [MaxLength(200)] public string? Chapitre { get; init; }
    [MaxLength(60)] public string? Niveau { get; init; }
    [RegularExpression("fr|en|ar")] public string? Langue { get; init; }
    [Range(1, 500)] public int? VolumeHoraire { get; init; }
    [MaxLength(20)] public List<string>? Objectifs { get; init; }
    [MaxLength(20)] public List<string>? Prerequis { get; init; }
    [MaxLength(2000)] public string? Instructions { get; init; }
    public string? ContenuPrecedent { get; init; }
}

public record DemandeGeneration([Required] TypeGeneration? Type, [Required] string ModelId,
    Guid? CibleId, [Required] Parametres Parametres);

public record DemandeRegeneration([MaxLength(2000)] string? Instructions, string? ModelId);

public record JobReponse(Guid Id, TypeGeneration Type, string ModelId, StatutJob Statut, string? ErreurCode, string? ErreurMessage,
    int? PromptVersion, DateTimeOffset CreeLe, DateTimeOffset? DemarreLe, DateTimeOffset? TermineLe, Guid? JobPrecedentId)
{
    public static JobReponse De(GenerationJob j) => new(j.Id, j.Type, j.ModeleId, j.Statut, j.ErreurCode, j.ErreurMessage,
        j.PromptVersion, j.CreeLe, j.DemarreLe, j.TermineLe, j.JobPrecedentId);
}

public record ResultatReponse(Guid JobId, TypeGeneration Type, JsonElement Contenu, int? TokensEntree, int? TokensSortie,
    long LatenceMs, decimal? Cout);

public record ModeleReponse(string Id, string Nom, TypeFournisseur Fournisseur, string Modele, bool Actif, bool Disponible);

public record ModeleModification([Required] bool? Actif, [MaxLength(120)] string? Modele);

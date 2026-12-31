using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Fournisseurs;

public record GenerationRequest(ModeleIa Modele, string Systeme, string Prompt, TypeGeneration Type, string Sujet, string? Chapitre);

public record GenerationResult(string Contenu, int? TokensEntree, int? TokensSortie, decimal? Cout = null);

/// <summary>Stratégie commune : le reste du service ignore quel fournisseur répond.</summary>
public interface ILLMProvider
{
    TypeFournisseur Type { get; }

    Task<GenerationResult> GenerateAsync(GenerationRequest request, CancellationToken cancellationToken);
}

/// <summary>Échec côté fournisseur, avec un message exploitable et sans détail sensible.</summary>
public class FournisseurException(string code, string message) : Exception(message)
{
    public string Code { get; } = code;
}

/// <summary>Lit les clés dans l'environnement, à partir du nom de variable enregistré avec le modèle.</summary>
public class Secrets(IConfiguration config)
{
    public bool Disponible(ModeleIa m) => m.ReferenceSecret is null || !string.IsNullOrWhiteSpace(config[m.ReferenceSecret]);

    public string Lire(ModeleIa m) => m.ReferenceSecret is not null && config[m.ReferenceSecret] is { Length: > 0 } cle
        ? cle.Trim()
        : throw new FournisseurException("CLE_ABSENTE", $"La clé {m.ReferenceSecret} n'est pas configurée sur le serveur.");
}

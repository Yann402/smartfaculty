using System.Collections.Concurrent;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
using NJsonSchema;

namespace SmartFaculty.Ia.Generation;

/// <summary>Une sortie de LLM est du texte non fiable : on en extrait le JSON puis on le compare au schéma attendu.</summary>
public partial class ValidateurSortie
{
    private readonly ConcurrentDictionary<string, JsonSchema> _schemas = new();

    public static string LireSchema(string nom) => File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "Schemas", nom));

    /// <summary>Renvoie le JSON normalisé, ou la liste des erreurs.</summary>
    public async Task<(string? Json, string? Erreur)> Valider(string texte, string schema)
    {
        JsonNode? noeud;
        try
        {
            noeud = JsonNode.Parse(ReparerEchappements(ExtraireObjet(texte)));
        }
        catch (JsonException ex)
        {
            return (null, "JSON illisible : " + ex.Message);
        }
        if (noeud is not JsonObject)
        {
            return (null, "La réponse n'est pas un objet JSON.");
        }
        RestaurerLatex(noeud);
        var json = noeud.ToJsonString();
        if (!_schemas.TryGetValue(schema, out var s))
        {
            s = _schemas[schema] = await JsonSchema.FromJsonAsync(LireSchema(schema));
        }
        var erreurs = s.Validate(json);
        return erreurs.Count == 0 ? (json, null)
            : (null, string.Join(" ; ", erreurs.Take(5).Select(e => $"{e.Path} : {e.Kind}")));
    }

    /// <summary>Beaucoup de modèles entourent le JSON d'une phrase ou d'un bloc ```json.</summary>
    private static string ExtraireObjet(string texte)
    {
        int debut = texte.IndexOf('{'), fin = texte.LastIndexOf('}');
        return debut >= 0 && fin > debut ? texte[debut..(fin + 1)] : texte;
    }

    /// <summary>Un LaTeX mal échappé comme \sigma est interdit en JSON : on double la barre oblique.</summary>
    private static string ReparerEchappements(string json) => EchappementInvalide().Replace(json, m => m.Value.Length == 2 && m.Value[1] == '\\' ? m.Value : "\\" + m.Value);

    /// <summary>\frac ou \theta non doublés sont lus comme des caractères de contrôle : on rétablit la commande LaTeX.</summary>
    private static void RestaurerLatex(JsonNode noeud)
    {
        switch (noeud)
        {
            case JsonObject o:
                foreach (var (cle, valeur) in o.ToList())
                {
                    if (valeur is JsonValue v && v.TryGetValue(out string? s)) o[cle] = Restaurer(s);
                    else if (valeur is not null) RestaurerLatex(valeur);
                }
                break;
            case JsonArray a:
                for (var i = 0; i < a.Count; i++)
                {
                    if (a[i] is JsonValue v && v.TryGetValue(out string? s)) a[i] = Restaurer(s);
                    else if (a[i] is { } enfant) RestaurerLatex(enfant);
                }
                break;
        }
    }

    private static string Restaurer(string s)
    {
        s = s.Replace("\f", "\\f").Replace("\b", "\\b");
        s = TabulationLatex().Replace(s, "\\t");
        return RetourLatex().Replace(s, "\\r");
    }

    // Soit une paire \\ (à laisser), soit une barre suivie d'un caractère que JSON n'autorise pas
    [GeneratedRegex(@"\\\\|\\(?![""\\/bfnrtu])")]
    private static partial Regex EchappementInvalide();

    [GeneratedRegex("\t(?=(heta|imes|ext|au|anh?|o)\\b|ext\\{)")]
    private static partial Regex TabulationLatex();

    [GeneratedRegex("\r(?=(ho|ight|angle)\\b)")]
    private static partial Regex RetourLatex();
}

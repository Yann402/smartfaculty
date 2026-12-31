using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Fournisseurs;

/// <summary>Adaptateur de l'API Gemini « generateContent ».</summary>
public class GeminiProvider(AppelHttp http, Secrets secrets) : ILLMProvider
{
    public TypeFournisseur Type => TypeFournisseur.GEMINI;

    public async Task<GenerationResult> GenerateAsync(GenerationRequest request, CancellationToken cancellationToken)
    {
        var m = request.Modele;
        var corps = new
        {
            systemInstruction = new { parts = new[] { new { text = request.Systeme } } },
            contents = new[] { new { role = "user", parts = new[] { new { text = request.Prompt } } } },
            generationConfig = new { responseMimeType = "application/json", maxOutputTokens = m.MaxTokens }
        };
        // La clé passe dans un en-tête, pas dans l'URL : une URL finit souvent dans les logs
        var r = await http.Poster($"{m.Endpoint}/models/{Uri.EscapeDataString(m.Modele)}:generateContent", corps,
            q => q.Headers.Add("x-goog-api-key", secrets.Lire(m)), cancellationToken);
        var candidat = r["candidates"]?[0];
        if (candidat?["finishReason"]?.GetValue<string>() == "MAX_TOKENS")
        {
            throw new FournisseurException("REPONSE_TRONQUEE", "La réponse dépasse la longueur autorisée, réduisez la demande.");
        }
        var contenu = string.Concat(candidat?["content"]?["parts"]?.AsArray()
            .Select(p => p?["text"]?.GetValue<string>()) ?? []);
        return contenu.Length == 0
            ? throw new FournisseurException("REPONSE_VIDE", "Réponse vide du fournisseur.")
            : new GenerationResult(contenu, r["usageMetadata"]?["promptTokenCount"]?.GetValue<int>(),
                r["usageMetadata"]?["candidatesTokenCount"]?.GetValue<int>());
    }
}

using System.Net.Http.Headers;
using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Fournisseurs;

/// <summary>Adaptateur du format OpenAI « chat/completions ». OpenRouter utilise le même : seule l'adresse change.</summary>
public class OpenAiProvider(AppelHttp http, Secrets secrets) : ILLMProvider
{
    public TypeFournisseur Type => TypeFournisseur.OPENAI;

    public async Task<GenerationResult> GenerateAsync(GenerationRequest request, CancellationToken cancellationToken)
    {
        var m = request.Modele;
        var corps = new Dictionary<string, object>
        {
            ["model"] = m.Modele,
            ["messages"] = new[]
            {
                new { role = "system", content = request.Systeme },
                new { role = "user", content = request.Prompt }
            },
            ["max_tokens"] = m.MaxTokens
        };
        if (m.Endpoint.Contains("openrouter.ai"))
        {
            // Le raisonnement interne compte dans max_tokens : sans plafond, il peut ne plus laisser de place à la réponse
            corps["reasoning"] = new { exclude = true, max_tokens = m.MaxTokens / 4 };
        }
        else
        {
            corps["response_format"] = new { type = "json_object" };
        }
        var r = await http.Poster(m.Endpoint + "/chat/completions", corps,
            q => q.Headers.Authorization = new AuthenticationHeaderValue("Bearer", secrets.Lire(m)), cancellationToken);
        var choix = r["choices"]?[0];
        if (choix?["finish_reason"]?.GetValue<string>() == "length")
        {
            throw new FournisseurException("REPONSE_TRONQUEE", "La réponse dépasse la longueur autorisée, réduisez la demande.");
        }
        var contenu = choix?["message"]?["content"]?.GetValue<string>();
        return string.IsNullOrWhiteSpace(contenu)
            ? throw new FournisseurException("REPONSE_VIDE", "Réponse vide du fournisseur.")
            : new GenerationResult(contenu, r["usage"]?["prompt_tokens"]?.GetValue<int>(),
                r["usage"]?["completion_tokens"]?.GetValue<int>(), r["usage"]?["cost"]?.GetValue<decimal>());
    }
}

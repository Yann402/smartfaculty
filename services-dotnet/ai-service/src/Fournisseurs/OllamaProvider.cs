using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Fournisseurs;

/// <summary>Adaptateur d'Ollama : modèle exécuté localement, sans clé et sans envoi de données à l'extérieur.</summary>
public class OllamaProvider(AppelHttp http) : ILLMProvider
{
    public TypeFournisseur Type => TypeFournisseur.OLLAMA;

    public async Task<GenerationResult> GenerateAsync(GenerationRequest request, CancellationToken cancellationToken)
    {
        var corps = new
        {
            model = request.Modele.Modele,
            stream = false,
            format = "json",
            options = new { num_predict = request.Modele.MaxTokens },
            messages = new[]
            {
                new { role = "system", content = request.Systeme },
                new { role = "user", content = request.Prompt }
            }
        };
        var r = await http.Poster(request.Modele.Endpoint + "/api/chat", corps, _ => { }, cancellationToken);
        var contenu = r["message"]?["content"]?.GetValue<string>();
        return string.IsNullOrWhiteSpace(contenu)
            ? throw new FournisseurException("REPONSE_VIDE", "Réponse vide du fournisseur.")
            : new GenerationResult(contenu, r["prompt_eval_count"]?.GetValue<int>(), r["eval_count"]?.GetValue<int>(), 0);
    }
}

using System.Text.Json;
using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Fournisseurs;

/// <summary>
/// Fournisseur simulé : réponses fixes, gratuites et hors ligne, pour les tests et la démonstration.
/// Le contenu annonce clairement qu'il est simulé.
/// </summary>
public class SimulatedProvider(IConfiguration config) : ILLMProvider
{
    private static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web);

    public TypeFournisseur Type => TypeFournisseur.SIMULE;

    public async Task<GenerationResult> GenerateAsync(GenerationRequest request, CancellationToken cancellationToken)
    {
        await Task.Delay(config.GetValue("SIMULATION_DELAI_MS", 1500), cancellationToken);
        var s = request.Sujet;
        var c = request.Chapitre ?? s;
        if (s.Contains("[panne]"))
        {
            throw new FournisseurException("ERREUR_FOURNISSEUR", "Panne simulée du fournisseur.");
        }
        if (s.Contains("[invalide]"))
        {
            return new GenerationResult("{\"titre\": 12}", 10, 5, 0);
        }
        object contenu = request.Type switch
        {
            TypeGeneration.CHAPTER_PLAN => new
            {
                description = $"[Simulé] Plan de cours pour « {s} ».",
                chapitres = new[] { "Introduction", "Fondements", "Mise en pratique", "Projet et synthèse" }.Select((t, i) => new
                {
                    titre = $"{t} : {s}",
                    description = $"Chapitre {i + 1} du module {s}.",
                    objectifs = new[] { $"Expliquer les notions du chapitre {i + 1}", "Les appliquer sur un exemple" },
                    prerequis = i == 0 ? Array.Empty<string>() : [$"Chapitre {i}"],
                    sections = new[] { "Notions clés", "Exemple guidé", "À retenir" }
                })
            },
            TypeGeneration.COURSE or TypeGeneration.SUMMARY or TypeGeneration.EXAMPLES => new
            {
                titre = c,
                sections = new[]
                {
                    new { titre = "Notions clés", contenu = $"[Simulé] Le chapitre **{c}** présente les notions essentielles.\n\n- une définition\n- une propriété\n- une limite" },
                    new { titre = "Formule et code", contenu = "La fonction sigmoïde : $\\sigma(x) = \\frac{1}{1 + e^{-x}}$\n\n```python\nimport math\n\ndef sigmoide(x):\n    return 1 / (1 + math.exp(-x))\n```" },
                    new { titre = "Schéma", contenu = "```mermaid\nflowchart LR\n  Entree --> Traitement --> Sortie\n```" }
                }
            },
            TypeGeneration.QUIZ => new
            {
                titre = $"Quiz : {c}",
                questions = Enumerable.Range(1, 3).Select(i => new
                {
                    enonce = $"[Simulé] Question {i} sur {c} ?",
                    choix = new[] { "Réponse A", "Réponse B", "Réponse C" },
                    bonneReponse = i % 3,
                    explication = "Explication simulée de la bonne réponse."
                })
            },
            TypeGeneration.OBJECTIVES or TypeGeneration.PREREQUISITES => new
            {
                elements = Enumerable.Range(1, 3).Select(i => new { libelle = $"[Simulé] Élément {i} pour {c}", description = "Description courte." })
            },
            _ => new
            {
                titre = $"{request.Type} : {c}",
                consigne = $"[Simulé] Réaliser l'activité sur {c}.",
                dureeMinutes = 90,
                contenu = "1. Lire l'énoncé\n2. Proposer une solution\n3. Vérifier le résultat",
                corrige = "Corrigé simulé, réservé à l'enseignant."
            }
        };
        return new GenerationResult(JsonSerializer.Serialize(contenu, Json), 100, 200, 0);
    }
}

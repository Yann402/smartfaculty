using System.Text.Json;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Generation;

public record PlanIa(string Description, List<ChapitreIa> Chapitres);
public record ChapitreIa(string Titre, string? Description, List<string>? Objectifs, List<string>? Prerequis, List<string>? Sections);
public record SectionsIa(string Titre, List<SectionIa> Sections);
public record SectionIa(string Titre, string Contenu);
public record ActiviteIa(string Titre, string Consigne, int DureeMinutes, string Contenu, string Corrige);
public record QuizIa(string Titre, List<QuestionIa> Questions);
public record QuestionIa(string Enonce, List<string> Choix, int BonneReponse, string Explication);
public record ListeIa(List<ElementIa> Elements);
public record ElementIa(string Libelle, string? Description);

/// <summary>Second contrôle, indépendant de celui d'ai-service : ce service ne fait pas confiance à ce qu'il reçoit.</summary>
public static class Propositions
{
    public static void Recevoir(DemandeGeneration d, JsonElement contenu)
    {
        var json = contenu.GetRawText();
        try
        {
            Verifier(d.Type, json);
        }
        catch (Exception ex) when (ex is JsonException or MetierException)
        {
            Echouer(d, "STRUCTURE_INVALIDE", "Le contenu généré est inutilisable. Relancez la génération.");
            return;
        }
        (d.Statut, d.Proposition, d.TermineLe) = (StatutDemande.TERMINEE, json, DateTimeOffset.UtcNow);
    }

    public static void Echouer(DemandeGeneration d, string? code, string? message) =>
        (d.Statut, d.ErreurCode, d.ErreurMessage, d.TermineLe) =
            (StatutDemande.ECHOUEE, code ?? "ERREUR", message ?? "La génération a échoué.", DateTimeOffset.UtcNow);

    public static object Verifier(TypeGeneration type, string json) => type switch
    {
        TypeGeneration.CHAPTER_PLAN => Lire<PlanIa>(json, p => p.Chapitres is { Count: > 0 and <= 30 } && p.Chapitres.All(c => Court(c.Titre))),
        TypeGeneration.COURSE or TypeGeneration.SUMMARY or TypeGeneration.EXAMPLES =>
            Lire<SectionsIa>(json, s => s.Sections is { Count: > 0 and <= 30 } && s.Sections.All(x => Court(x.Titre) && !string.IsNullOrWhiteSpace(x.Contenu))),
        TypeGeneration.QUIZ => Lire<QuizIa>(json, q => Court(q.Titre) && q.Questions is { Count: > 0 and <= 50 }
            && q.Questions.All(x => x.Choix is { Count: >= 2 } && x.BonneReponse >= 0 && x.BonneReponse < x.Choix.Count)),
        TypeGeneration.OBJECTIVES or TypeGeneration.PREREQUISITES =>
            Lire<ListeIa>(json, l => l.Elements is { Count: > 0 and <= 30 } && l.Elements.All(e => !string.IsNullOrWhiteSpace(e.Libelle))),
        _ => Lire<ActiviteIa>(json, a => Court(a.Titre) && !string.IsNullOrWhiteSpace(a.Contenu))
    };

    private static bool Court(string? titre) => !string.IsNullOrWhiteSpace(titre) && titre.Length <= 200;

    private static T Lire<T>(string json, Func<T, bool> valide) where T : class =>
        JsonSerializer.Deserialize<T>(json, Hebergement.Json) is { } v && valide(v) ? v
            : throw MetierException.Invalide("STRUCTURE_INVALIDE", "Le contenu ne respecte pas la structure attendue.");
}

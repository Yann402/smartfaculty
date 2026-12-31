using Microsoft.AspNetCore.Diagnostics;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Npgsql;

namespace SmartFaculty.Pedagogique.Commun;

/// <summary>Erreur métier : porte le statut HTTP et un code stable que le frontend peut tester.</summary>
public class MetierException(int statut, string code, string message) : Exception(message)
{
    public int Statut { get; } = statut;
    public string Code { get; } = code;

    public static MetierException Introuvable(string code, string message) => new(404, code, message);
    public static MetierException Conflit(string code, string message) => new(409, code, message);
    public static MetierException Invalide(string code, string message) => new(400, code, message);
    public static MetierException Interdit() => new(403, "ACCES_REFUSE", "Opération hors de vos droits ou de votre périmètre.");
    public static MetierException Indisponible(string code, string message) => new(503, code, message);
}

/// <summary>Même format d'erreur que les services Java : Problem Details, code métier et correlationId.</summary>
public sealed class GestionErreurs(ILogger<GestionErreurs> log) : IExceptionHandler
{
    public async ValueTask<bool> TryHandleAsync(HttpContext http, Exception ex, CancellationToken ct)
    {
        var (statut, code, message) = ex switch
        {
            MetierException m => (m.Statut, m.Code, m.Message),
            DbUpdateConcurrencyException => (409, "MODIFICATION_CONCURRENTE", "La donnée a été modifiée entre-temps, rechargez-la puis réessayez."),
            DbUpdateException { InnerException: PostgresException { SqlState: PostgresErrorCodes.UniqueViolation } } =>
                (409, "CONTRAINTE_VIOLEE", "Cette donnée existe déjà."),
            BadHttpRequestException b => (b.StatusCode, "REQUETE_INVALIDE", "La requête est invalide."),
            _ => (500, "ERREUR_INTERNE", "Une erreur interne est survenue.")
        };
        if (statut >= 500 && ex is not MetierException)
        {
            log.LogError(ex, "Erreur inattendue"); // la trace reste dans les logs, jamais dans la réponse
        }
        await Ecrire(http, statut, code, message, ct);
        return true;
    }

    public static Task Ecrire(HttpContext http, int statut, string code, string message, CancellationToken ct = default)
    {
        http.Response.StatusCode = statut;
        return http.Response.WriteAsJsonAsync(Probleme(http, statut, code, message), options: null,
            contentType: "application/problem+json", cancellationToken: ct);
    }

    public static ProblemDetails Probleme(HttpContext http, int statut, string code, string message)
    {
        var p = new ProblemDetails { Status = statut, Detail = message, Instance = http.Request.Path };
        p.Extensions["code"] = code;
        p.Extensions["correlationId"] = Correlation.Courant;
        return p;
    }

    public static IActionResult ChampsInvalides(ActionContext contexte)
    {
        var p = Probleme(contexte.HttpContext, 400, "ENTREE_INVALIDE", "La requête contient des champs invalides.");
        p.Extensions["champs"] = contexte.ModelState.Where(c => c.Value?.Errors.Count > 0)
            .ToDictionary(c => c.Key, c => c.Value!.Errors[0].ErrorMessage);
        return new BadRequestObjectResult(p);
    }
}

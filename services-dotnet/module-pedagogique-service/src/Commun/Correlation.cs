using System.Text.RegularExpressions;

namespace SmartFaculty.Pedagogique.Commun;

/// <summary>Identifiant commun à tous les services pour suivre une même requête dans les logs.</summary>
public static partial class Correlation
{
    public const string Entete = "X-Correlation-Id";
    private static readonly AsyncLocal<string?> Valeur = new();

    public static string Courant
    {
        get => Valeur.Value ??= "systeme-" + Guid.NewGuid();
        set => Valeur.Value = value;
    }

    public static async Task Middleware(HttpContext http, RequestDelegate suite)
    {
        // Valeur venant du client : on n'accepte qu'un format simple pour ne pas polluer les logs
        var recu = http.Request.Headers[Entete].ToString();
        Courant = FormatSimple().IsMatch(recu) ? recu : Guid.NewGuid().ToString();
        System.Diagnostics.Activity.Current?.SetTag("correlationId", Courant);
        http.Response.Headers[Entete] = Courant;
        http.Response.Headers["X-Instance"] = Environment.MachineName;
        var log = http.RequestServices.GetRequiredService<ILoggerFactory>().CreateLogger("Requete");
        using (log.BeginScope(new Dictionary<string, object> { ["correlationId"] = Courant }))
        {
            await suite(http);
        }
    }

    [GeneratedRegex("^[A-Za-z0-9-]{1,64}$")]
    private static partial Regex FormatSimple();
}

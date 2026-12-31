using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.Authorization;
using Microsoft.IdentityModel.Protocols;
using Microsoft.IdentityModel.Protocols.OpenIdConnect;
using Microsoft.IdentityModel.Tokens;

namespace SmartFaculty.Pedagogique.Commun;

/// <summary>Vérifie localement les JWT émis par security-service (signature, expiration, issuer, audience).</summary>
public static class Securite
{
    public static void AjouterJwt(this IServiceCollection services, IConfiguration config)
    {
        var issuer = config["OIDC_ISSUER"] ?? "http://localhost:9000";
        var jwks = config["OIDC_JWKS_URI"] ?? issuer + "/oauth2/jwks";
        services.AddAuthentication(JwtBearerDefaults.AuthenticationScheme).AddJwtBearer(o =>
        {
            o.MapInboundClaims = false; // garder les noms de claims d'origine
            o.RequireHttpsMetadata = false; // clés lues sur le réseau interne ; HTTPS à imposer en production
            o.ConfigurationManager = new ConfigurationManager<OpenIdConnectConfiguration>(jwks, new LecteurJwks(issuer),
                new HttpDocumentRetriever { RequireHttps = false });
            o.TokenValidationParameters = new TokenValidationParameters
            {
                ValidIssuer = issuer,
                ValidAudience = "smartfaculty-api",
                ValidAlgorithms = [SecurityAlgorithms.RsaSha256],
                NameClaimType = "sub",
                RoleClaimType = "roles",
                ClockSkew = TimeSpan.FromSeconds(60)
            };
            o.Events = new JwtBearerEvents
            {
                OnChallenge = async c =>
                {
                    c.HandleResponse();
                    c.Response.Headers.WWWAuthenticate = "Bearer";
                    await GestionErreurs.Ecrire(c.HttpContext, 401, "NON_AUTHENTIFIE", "Jeton absent, invalide ou expiré.");
                },
                OnForbidden = c => GestionErreurs.Ecrire(c.HttpContext, 403, "ACCES_REFUSE", "Opération hors de vos droits ou de votre périmètre.")
            };
        });
        // Toute route exige un jeton, sauf mention contraire explicite
        services.AddAuthorizationBuilder().SetFallbackPolicy(new AuthorizationPolicyBuilder().RequireAuthenticatedUser().Build());
        services.AddHttpContextAccessor();
        services.AddScoped<Utilisateur>();
    }

    /// <summary>L'adresse publique (issuer) n'est pas joignable depuis un conteneur : on lit directement les clés internes.</summary>
    private sealed class LecteurJwks(string issuer) : IConfigurationRetriever<OpenIdConnectConfiguration>
    {
        public async Task<OpenIdConnectConfiguration> GetConfigurationAsync(string adresse, IDocumentRetriever lecteur, CancellationToken ct)
        {
            var c = new OpenIdConnectConfiguration { Issuer = issuer };
            foreach (var cle in new JsonWebKeySet(await lecteur.GetDocumentAsync(adresse, ct)).GetSigningKeys())
            {
                c.SigningKeys.Add(cle);
            }
            return c;
        }
    }
}

/// <summary>Droits de l'utilisateur courant, lus dans son JWT. Le rôle seul ne suffit pas : le périmètre compte aussi.</summary>
public class Utilisateur(IHttpContextAccessor http)
{
    private System.Security.Claims.ClaimsPrincipal Principal => http.HttpContext?.User ?? throw MetierException.Interdit();

    public string Id => Principal.FindFirst("sub")?.Value ?? throw MetierException.Interdit();
    public Guid? ProfesseurId => Guid.TryParse(Principal.FindFirst("professeur_id")?.Value, out var id) ? id : null;
    public HashSet<Guid> Facultes => Identifiants("facultes");
    public HashSet<Guid> Filieres => Identifiants("filieres");
    public string? Autorisation => http.HttpContext?.Request.Headers.Authorization.ToString();

    public bool A(string role) => Principal.IsInRole(role);
    public bool EstAdminGlobal => A("ADMIN_GLOBAL");
    public bool Administre(Guid faculteId) => EstAdminGlobal || (A("ADMIN_FACULTE") && Facultes.Contains(faculteId));
    public bool Gere(Guid faculteId, Guid filiereId) =>
        Administre(faculteId) || (A("COORDINATEUR") && Filieres.Contains(filiereId));

    public static void Exiger(bool autorise)
    {
        if (!autorise)
        {
            throw MetierException.Interdit();
        }
    }

    private HashSet<Guid> Identifiants(string claim) => Principal.FindAll(claim).Select(c => Guid.Parse(c.Value)).ToHashSet();
}

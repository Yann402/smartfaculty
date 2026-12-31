using System.Text.Json;
using System.Text.Json.Serialization;
using Microsoft.EntityFrameworkCore;
using Microsoft.OpenApi;
using Prometheus;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Commun;

/// <summary>Réglages techniques communs aux services .NET.</summary>
public static class Hebergement
{
    public static readonly JsonSerializerOptions Json = Configurer(new JsonSerializerOptions(JsonSerializerDefaults.Web));

    private static JsonSerializerOptions Configurer(JsonSerializerOptions o)
    {
        o.Converters.Add(new JsonStringEnumConverter());
        return o;
    }

    public static void AjouterSocle(this WebApplicationBuilder b, string nom)
    {
        b.Logging.ClearProviders();
        b.Logging.AddSimpleConsole(o => { o.IncludeScopes = true; o.SingleLine = true; o.TimestampFormat = "yyyy-MM-ddTHH:mm:ssZ "; o.UseUtcTimestamp = true; });
        b.AjouterTraces();
        b.Services.AddDbContext<BaseDonnees>(o => o.UseNpgsql(b.Configuration["DB_CONNEXION"] ?? "Host=localhost"));
        b.Services.AddControllers().AddJsonOptions(o => Configurer(o.JsonSerializerOptions))
            .ConfigureApiBehaviorOptions(o => o.InvalidModelStateResponseFactory = GestionErreurs.ChampsInvalides);
        b.Services.AddExceptionHandler<GestionErreurs>();
        b.Services.AddProblemDetails();
        b.Services.AjouterJwt(b.Configuration);
        b.Services.AddHealthChecks().AddDbContextCheck<BaseDonnees>();
        b.Services.AddOpenApi(o => o.AddDocumentTransformer((doc, _, _) =>
        {
            var passerelle = b.Configuration["PASSERELLE_URL"] ?? "http://localhost:8080";
            var issuer = b.Configuration["OIDC_ISSUER"] ?? "http://localhost:9000";
            doc.Info = new OpenApiInfo { Title = "SmartFaculty - " + nom, Version = "1.0" };
            doc.Servers = [new OpenApiServer { Url = passerelle }];
            doc.Components ??= new OpenApiComponents();
            doc.Components.SecuritySchemes ??= new Dictionary<string, IOpenApiSecurityScheme>();
            doc.Components.SecuritySchemes["oidc"] = new OpenApiSecurityScheme
            {
                Type = SecuritySchemeType.OAuth2,
                Flows = new OpenApiOAuthFlows
                {
                    AuthorizationCode = new OpenApiOAuthFlow
                    {
                        AuthorizationUrl = new Uri(issuer + "/oauth2/authorize"),
                        TokenUrl = new Uri(issuer + "/oauth2/token"),
                        Scopes = new Dictionary<string, string> { ["openid"] = "Identité" }
                    }
                }
            };
            doc.Security = [new OpenApiSecurityRequirement { [new OpenApiSecuritySchemeReference("oidc", doc)] = [] }];
            return Task.CompletedTask;
        }));
    }

    public static async Task DemarrerSocle(this WebApplication app)
    {
        app.Use((HttpContext http, RequestDelegate suite) => Correlation.Middleware(http, suite));
        app.UseExceptionHandler();
        app.UseHttpMetrics();
        app.UseAuthentication();
        app.UseAuthorization();
        app.MapControllers();
        // Réseau interne uniquement : la passerelle ne route pas ces adresses
        app.MapHealthChecks("/health").AllowAnonymous();
        app.MapMetrics().AllowAnonymous();
        app.MapOpenApi("/v3/api-docs").AllowAnonymous();
        using (var portee = app.Services.CreateScope())
        {
            await portee.ServiceProvider.GetRequiredService<BaseDonnees>().Database.MigrateAsync();
        }
        await app.RunAsync();
    }

    /// <summary>Noms PostgreSQL en minuscules_avec_soulignés, comme dans les bases des services Java.</summary>
    public static void NomsPostgres(this ModelBuilder modele)
    {
        foreach (var e in modele.Model.GetEntityTypes())
        {
            e.SetTableName(Souligner(e.ClrType.Name));
            foreach (var p in e.GetProperties())
            {
                p.SetColumnName(Souligner(p.Name));
                if (p.ClrType.IsEnum)
                {
                    p.SetProviderClrType(typeof(string)); // lisible en base, et insensible à l'ordre de l'énumération
                    p.SetMaxLength(30);
                }
            }
        }
    }

    private static string Souligner(string nom) =>
        string.Concat(nom.Select((c, i) => char.IsUpper(c) ? (i > 0 ? "_" : "") + char.ToLowerInvariant(c) : c.ToString()));
}

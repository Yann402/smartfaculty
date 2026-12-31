using Microsoft.Extensions.Http.Resilience;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Contenus;
using SmartFaculty.Pedagogique.Evenements;
using SmartFaculty.Pedagogique.Referentiel;

var builder = WebApplication.CreateBuilder(args);
builder.AjouterSocle("module-pedagogique-service");

builder.Services.AddScoped<Editeur>();
builder.Services.AddScoped<PublicationService>();
builder.Services.AjouterEvenements<TraitementEvenements>(builder.Configuration);

if (Kafka.Actif(builder.Configuration))
{
    builder.Services.AddScoped<IReferentiel, ReferentielProjections>();
    builder.Services.AddScoped<IServiceIa, ServiceIaKafka>();
}
else
{
    builder.Services.AddMemoryCache();
    builder.Services.AddTransient<PropagationIdentite>();
    builder.Services.AddScoped<IReferentiel, ReferentielHttp>();
    builder.Services.AddScoped<IServiceIa, ServiceIaHttp>();
    AjouterClient("filiere", "FILIERE_URL", "http://localhost:8081");
    AjouterClient("enseignement", "ENSEIGNEMENT_URL", "http://localhost:8083");
    AjouterClient("ia", "IA_URL", "http://localhost:8092");
}

await builder.Build().DemarrerSocle();

// Délais, tentatives et circuit breaker : pipeline standard de Microsoft.Extensions.Http.Resilience
void AjouterClient(string nom, string variable, string defaut) =>
    builder.Services.AddHttpClient(nom, c => c.BaseAddress = new Uri((builder.Configuration[variable] ?? defaut).TrimEnd('/') + "/"))
        .AddHttpMessageHandler<PropagationIdentite>()
        .AddStandardResilienceHandler(o =>
        {
            o.AttemptTimeout.Timeout = TimeSpan.FromSeconds(3);
            o.TotalRequestTimeout.Timeout = TimeSpan.FromSeconds(8);
            o.Retry.MaxRetryAttempts = 2; // sans risque : lectures, ou création avec Idempotency-Key
            o.Retry.Delay = TimeSpan.FromMilliseconds(200);
            o.CircuitBreaker.SamplingDuration = TimeSpan.FromSeconds(20);
            o.CircuitBreaker.MinimumThroughput = 5;
            o.CircuitBreaker.FailureRatio = 0.5;
            o.CircuitBreaker.BreakDuration = TimeSpan.FromSeconds(10);
        });

public partial class Program;

using Microsoft.Extensions.Http.Resilience;
using Polly;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Evenements;
using SmartFaculty.Ia.Fournisseurs;
using SmartFaculty.Ia.Generation;

var builder = WebApplication.CreateBuilder(args);
builder.AjouterSocle("ai-service");

builder.Services.AddSingleton<Secrets>();
builder.Services.AddSingleton<ValidateurSortie>();
builder.Services.AddScoped<GenerationService>();
// Stratégies : une par format de fournisseur
builder.Services.AddScoped<ILLMProvider, SimulatedProvider>();
builder.Services.AddScoped<ILLMProvider, OpenAiProvider>();
builder.Services.AddScoped<ILLMProvider, GeminiProvider>();
builder.Services.AddScoped<ILLMProvider, OllamaProvider>();

builder.Services.AddHttpClient<AppelHttp>(c => c.Timeout = Timeout.InfiniteTimeSpan) // le délai est géré ci-dessous
    .AddResilienceHandler("llm", p => p
        // On ne réessaie que si le fournisseur n'a rien produit (429, 503) : jamais après un délai dépassé,
        // car la première demande a pu être exécutée et facturée
        .AddRetry(new HttpRetryStrategyOptions
        {
            MaxRetryAttempts = 2, Delay = TimeSpan.FromSeconds(2), BackoffType = DelayBackoffType.Exponential, UseJitter = true,
            ShouldHandle = a => ValueTask.FromResult((int?)a.Outcome.Result?.StatusCode is 429 or 503)
        })
        .AddCircuitBreaker(new HttpCircuitBreakerStrategyOptions
        {
            SamplingDuration = TimeSpan.FromMinutes(6), MinimumThroughput = 5, FailureRatio = 0.5, BreakDuration = TimeSpan.FromSeconds(30)
        })
        .AddTimeout(TimeSpan.FromSeconds(builder.Configuration.GetValue("IA_DELAI_SECONDES", 150))))
    .SelectPipelineByAuthority(); // un circuit par fournisseur : la panne de l'un ne bloque pas les autres

builder.Services.AddHostedService<Initialisation>();
builder.Services.AjouterEvenements<TraitementDemandes>(builder.Configuration);
builder.Services.AddHostedService<Executeur>();

await builder.Build().DemarrerSocle();

public partial class Program;

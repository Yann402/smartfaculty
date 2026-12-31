using System.Net;
using System.Net.Http.Headers;
using System.Text.Json;
using Microsoft.Extensions.Caching.Memory;
using Polly.CircuitBreaker;
using Polly.Timeout;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;
using SmartFaculty.Pedagogique.Generation;

namespace SmartFaculty.Pedagogique.Referentiel;

/// <summary>Transmet le JWT de l'utilisateur et le correlationId : le service appelé applique les droits de l'utilisateur réel.</summary>
public class PropagationIdentite(IHttpContextAccessor http) : DelegatingHandler
{
    protected override Task<HttpResponseMessage> SendAsync(HttpRequestMessage requete, CancellationToken ct)
    {
        if (http.HttpContext?.Request.Headers.Authorization.ToString() is { Length: > 0 } jeton)
        {
            requete.Headers.Authorization = AuthenticationHeaderValue.Parse(jeton);
        }
        requete.Headers.TryAddWithoutValidation(Correlation.Entete, Correlation.Courant);
        return base.SendAsync(requete, ct);
    }
}

internal static class Appel
{
    /// <summary>Une panne n'est jamais confondue avec une absence : elle donne toujours 503.</summary>
    public static async Task<HttpResponseMessage> Proteger(string service, Func<Task<HttpResponseMessage>> appel)
    {
        try
        {
            var r = await appel();
            return (int)r.StatusCode >= 500 ? throw Indisponible(service) : r;
        }
        catch (Exception ex) when (ex is HttpRequestException or BrokenCircuitException or TimeoutRejectedException)
        {
            throw Indisponible(service);
        }
    }

    private static MetierException Indisponible(string service) =>
        MetierException.Indisponible("SERVICE_INDISPONIBLE", $"{service} est indisponible, réessayez plus tard.");
}

/// <summary>V1 : lecture directe chez les services propriétaires, avec HttpClient résilient.</summary>
public class ReferentielHttp(IHttpClientFactory clients, IMemoryCache cache) : IReferentiel
{
    private record ModuleDto(Guid Id, string Intitule, Guid FiliereId, Guid FaculteId, string Statut);
    private record PageDto(long TotalElements);

    public async Task<ModuleInfo> Module(Guid moduleId, CancellationToken ct)
    {
        using var r = await Appel.Proteger("filiere-service", () => clients.CreateClient("filiere").GetAsync($"api/modules/{moduleId}", ct));
        if (r.StatusCode == HttpStatusCode.NotFound)
        {
            throw MetierException.Introuvable("MODULE_INTROUVABLE", "Module introuvable : " + moduleId);
        }
        r.EnsureSuccessStatusCode();
        var m = (await r.Content.ReadFromJsonAsync<ModuleDto>(Hebergement.Json, ct))!;
        return new ModuleInfo(m.Id, m.Intitule, m.FiliereId, m.FaculteId, m.Statut == "ACTIF");
    }

    public async Task<bool> EstAffecte(Guid professeurId, Guid moduleId, CancellationToken ct)
    {
        var cle = (professeurId, moduleId);
        if (cache.TryGetValue(cle, out bool connu))
        {
            return connu;
        }
        using var r = await Appel.Proteger("enseignement-service", () => clients.CreateClient("enseignement")
            .GetAsync($"api/enseignements?professeurId={professeurId}&moduleId={moduleId}&statut=ACTIVE&size=1", ct));
        if (r.StatusCode is HttpStatusCode.Forbidden)
        {
            return false;
        }
        r.EnsureSuccessStatusCode();
        var affecte = (await r.Content.ReadFromJsonAsync<PageDto>(Hebergement.Json, ct))!.TotalElements > 0;
        // Évite un appel par modification ; un retrait de droit prend donc effet en 30 s au plus
        return cache.Set(cle, affecte, TimeSpan.FromSeconds(30));
    }
}

/// <summary>V1 : tâche HTTP asynchrone. L'identifiant de la demande sert de clé d'idempotence.</summary>
public class ServiceIaHttp(IHttpClientFactory clients) : IServiceIa
{
    private record JobDto(string Statut, string? ErreurCode, string? ErreurMessage);
    private record ResultatDto(JsonElement Contenu);
    private record ErreurDto(string? Code, string? Detail);

    public async Task Demander(DemandeGeneration d, object parametres, CancellationToken ct)
    {
        using var r = await Appel.Proteger("ai-service", () =>
        {
            var q = new HttpRequestMessage(HttpMethod.Post, "api/ai/generations")
            {
                Content = JsonContent.Create(new { type = d.Type, modelId = d.ModelId, cibleId = d.ChapitreId ?? d.ModulePedagogiqueId, parametres }, options: Hebergement.Json)
            };
            q.Headers.Add("Idempotency-Key", d.Id.ToString());
            return clients.CreateClient("ia").SendAsync(q, ct);
        });
        if (!r.IsSuccessStatusCode)
        {
            var e = await r.Content.ReadFromJsonAsync<ErreurDto>(Hebergement.Json, ct);
            throw new MetierException((int)r.StatusCode, e?.Code ?? "GENERATION_REFUSEE", e?.Detail ?? "Génération refusée.");
        }
    }

    public async Task Actualiser(DemandeGeneration d, CancellationToken ct)
    {
        var ia = clients.CreateClient("ia");
        using var r = await Appel.Proteger("ai-service", () => ia.GetAsync($"api/ai/generations/{d.Id}", ct));
        if (!r.IsSuccessStatusCode)
        {
            return; // tâche d'un autre utilisateur : on montre simplement le dernier état connu
        }
        var job = (await r.Content.ReadFromJsonAsync<JobDto>(Hebergement.Json, ct))!;
        if (job.Statut == "FAILED")
        {
            Propositions.Echouer(d, job.ErreurCode, job.ErreurMessage);
        }
        else if (job.Statut == "COMPLETED")
        {
            using var c = await Appel.Proteger("ai-service", () => ia.GetAsync($"api/ai/generations/{d.Id}/resultat", ct));
            c.EnsureSuccessStatusCode();
            Propositions.Recevoir(d, (await c.Content.ReadFromJsonAsync<ResultatDto>(Hebergement.Json, ct))!.Contenu);
        }
    }
}

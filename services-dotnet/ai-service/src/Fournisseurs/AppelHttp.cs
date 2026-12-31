using System.Net;
using System.Text.Json;
using System.Text.Json.Nodes;
using Polly.CircuitBreaker;
using Polly.Timeout;

namespace SmartFaculty.Ia.Fournisseurs;

/// <summary>Envoi HTTP commun aux adaptateurs : traduit les erreurs réseau en erreurs métier.</summary>
public class AppelHttp(HttpClient http, ILogger<AppelHttp> log)
{
    public async Task<JsonNode> Poster(string url, object corps, Action<HttpRequestMessage> entetes, CancellationToken ct)
    {
        using var requete = new HttpRequestMessage(HttpMethod.Post, url) { Content = JsonContent.Create(corps) };
        entetes(requete);
        try
        {
            using var reponse = await http.SendAsync(requete, ct);
            var texte = await reponse.Content.ReadAsStringAsync(ct);
            if (!reponse.IsSuccessStatusCode)
            {
                log.LogWarning("Fournisseur {Hote} : HTTP {Statut} {Extrait}", requete.RequestUri!.Host, (int)reponse.StatusCode,
                    texte.Length > 300 ? texte[..300] : texte);
                throw reponse.StatusCode switch
                {
                    HttpStatusCode.Unauthorized =>
                        new FournisseurException("CLE_REFUSEE", "Le fournisseur ne reconnaît pas la clé API : elle est mal copiée, désactivée ou supprimée."),
                    HttpStatusCode.Forbidden =>
                        new FournisseurException("ACCES_REFUSE", "Le fournisseur reconnaît la clé mais refuse cette demande."),
                    HttpStatusCode.TooManyRequests =>
                        new FournisseurException("LIMITE_FOURNISSEUR", "Limite du fournisseur atteinte, réessayez plus tard ou changez de modèle."),
                    HttpStatusCode.NotFound =>
                        new FournisseurException("MODELE_INCONNU", "Ce modèle n'existe plus chez le fournisseur."),
                    _ => new FournisseurException("ERREUR_FOURNISSEUR", $"Le fournisseur a répondu HTTP {(int)reponse.StatusCode}.")
                };
            }
            return JsonNode.Parse(texte) ?? throw new FournisseurException("REPONSE_VIDE", "Réponse vide du fournisseur.");
        }
        catch (BrokenCircuitException)
        {
            throw new FournisseurException("CIRCUIT_OUVERT", "Le fournisseur est en panne, les appels sont suspendus un moment.");
        }
        catch (TimeoutRejectedException)
        {
            throw new FournisseurException("DELAI_DEPASSE", "Le fournisseur n'a pas répondu à temps.");
        }
        catch (Exception ex) when (ex is HttpRequestException or JsonException)
        {
            log.LogWarning("Fournisseur injoignable : {Message}", ex.Message);
            throw new FournisseurException("FOURNISSEUR_INJOIGNABLE", "Le fournisseur est injoignable.");
        }
    }
}

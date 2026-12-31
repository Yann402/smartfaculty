using System.Text.Json;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Evenements;

/// <summary>Port de publication : ne fait rien en V1, écrit dans l'outbox en V2.</summary>
public interface IPublication
{
    /// <summary>L'appelant enregistre ensuite le contexte : la donnée et l'événement partent ensemble, ou pas du tout.</summary>
    void Publier(string topic, string type, Guid agregat, long version, object payload);
}

public sealed class SansPublication : IPublication
{
    public void Publier(string topic, string type, Guid agregat, long version, object payload)
    {
        // V1 : aucun événement
    }
}

public sealed class PublicationOutbox(BaseDonnees db) : IPublication
{
    public void Publier(string topic, string type, Guid agregat, long version, object payload)
    {
        var e = new Evenement(Guid.NewGuid(), type, Evenement.VersionSchema, agregat, version, DateTimeOffset.UtcNow,
            Correlation.Courant, JsonSerializer.SerializeToElement(payload, Hebergement.Json));
        db.Outbox.Add(new Outbox
        {
            EventId = e.EventId, Topic = topic, AggregateId = agregat, Contenu = JsonSerializer.Serialize(e, Hebergement.Json)
        });
    }
}

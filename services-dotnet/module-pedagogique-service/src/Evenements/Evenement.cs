using System.Text.Json;

namespace SmartFaculty.Pedagogique.Evenements;

/// <summary>Enveloppe commune à tous les événements (contrat : contracts/asyncapi.yaml).</summary>
public record Evenement(Guid EventId, string EventType, int SchemaVersion, Guid AggregateId, long AggregateVersion,
    DateTimeOffset OccurredAt, string CorrelationId, JsonElement Payload)
{
    public const int VersionSchema = 1;
}

/// <summary>Événement à envoyer, enregistré dans la même transaction que la donnée métier.</summary>
public class Outbox
{
    public long Id { get; init; }
    public Guid EventId { get; init; }
    public required string Topic { get; init; }
    public Guid AggregateId { get; init; }
    public required string Contenu { get; init; }
    public DateTimeOffset CreeLe { get; init; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? PublieLe { get; set; }
}

/// <summary>Inbox : un eventId déjà présent n'est pas traité une seconde fois.</summary>
public class EvenementTraite
{
    public Guid EventId { get; init; }
    public DateTimeOffset TraiteLe { get; init; } = DateTimeOffset.UtcNow;
}

/// <summary>Erreur permanente : réessayer ne servirait à rien, le message part directement au Dead Letter Topic.</summary>
public class MessageInvalideException(string message) : Exception(message);

using System.Text.Json;
using Confluent.Kafka;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Evenements;

/// <summary>Traite un événement. Tout ce qui est écrit dans la base fait partie de la transaction ouverte par le consommateur.</summary>
public interface ITraitement
{
    IReadOnlyCollection<string> Topics { get; }
    Task Traiter(string topic, Evenement evenement, CancellationToken arret);
}

/// <summary>Consommateur idempotent : inbox et effet dans la même transaction, tentatives bornées, puis Dead Letter Topic.</summary>
public sealed class Consommateur(IServiceScopeFactory portees, IProducer<string, string> producteur, IConfiguration config,
    ILogger<Consommateur> log) : BackgroundService
{
    public const string Groupe = "module-pedagogique-service";
    public const string SuffixeDlt = ".pedagogique.dlt";
    private const int Tentatives = 5;

    protected override Task ExecuteAsync(CancellationToken arret) => Task.Run(() => Boucle(arret), arret);

    private async Task Boucle(CancellationToken arret)
    {
        using var c = new ConsumerBuilder<string, string>(new ConsumerConfig
        {
            BootstrapServers = config["KAFKA_SERVERS"],
            GroupId = Groupe,
            AutoOffsetReset = AutoOffsetReset.Earliest, // un nouveau groupe lit tout l'historique
            EnableAutoCommit = false,                   // l'offset n'avance qu'après un traitement réussi
            PartitionAssignmentStrategy = PartitionAssignmentStrategy.CooperativeSticky,
            TopicMetadataRefreshIntervalMs = 5000 // un topic créé après le démarrage est découvert en 5 s, au lieu de 5 min
        }).SetErrorHandler((_, e) => log.LogWarning("Kafka : {Raison}", e.Reason)).Build();
        using (var portee = portees.CreateScope())
        {
            c.Subscribe(portee.ServiceProvider.GetRequiredService<ITraitement>().Topics);
        }
        try
        {
            while (!arret.IsCancellationRequested)
            {
                ConsumeResult<string, string> m;
                try
                {
                    m = c.Consume(arret);
                }
                catch (ConsumeException ex)
                {
                    log.LogWarning("Lecture Kafka impossible : {Raison}", ex.Error.Reason);
                    await Task.Delay(1000, arret);
                    continue;
                }
                if (await TraiterAvecTentatives(m, arret))
                {
                    Valider(c, m);
                }
                else
                {
                    c.Seek(m.TopicPartitionOffset); // ni traité ni mis au DLT : on ne perd pas le message
                    await Task.Delay(2000, arret);
                }
            }
        }
        catch (OperationCanceledException)
        {
            // arrêt normal
        }
        finally
        {
            c.Close();
        }
    }

    private void Valider(IConsumer<string, string> c, ConsumeResult<string, string> m)
    {
        try
        {
            c.Commit(m);
        }
        catch (KafkaException ex)
        {
            // Sans gravité : le message sera relu, et l'inbox l'ignorera
            log.LogWarning("Validation de l'offset impossible : {Raison}", ex.Error.Reason);
        }
    }

    private async Task<bool> TraiterAvecTentatives(ConsumeResult<string, string> m, CancellationToken arret)
    {
        for (var essai = 1; ; essai++)
        {
            try
            {
                await Traiter(m, arret);
                return true;
            }
            catch (Exception ex) when (ex is not OperationCanceledException)
            {
                var permanente = ex is JsonException or MessageInvalideException or MetierException;
                if (!permanente && essai < Tentatives)
                {
                    log.LogWarning("Essai {Essai} en échec pour {Position} : {Message}", essai, m.TopicPartitionOffset, ex.Message);
                    await Task.Delay(TimeSpan.FromMilliseconds(500 * Math.Pow(2, essai - 1)), arret);
                    continue;
                }
                log.LogError("Message {Position} envoyé au DLT : {Message}", m.TopicPartitionOffset, ex.Message);
                return await EnvoyerAuDlt(m, arret);
            }
        }
    }

    private async Task Traiter(ConsumeResult<string, string> m, CancellationToken arret)
    {
        var e = JsonSerializer.Deserialize<Evenement>(m.Message.Value, Hebergement.Json);
        if (e is null || e.EventId == Guid.Empty || e.AggregateId == Guid.Empty || e.Payload.ValueKind != JsonValueKind.Object)
        {
            throw new MessageInvalideException("Champ obligatoire absent");
        }
        if (e.SchemaVersion != Evenement.VersionSchema)
        {
            throw new MessageInvalideException("Version de schéma non prise en charge : " + e.SchemaVersion);
        }
        Correlation.Courant = e.CorrelationId;
        using var trace = Traces.Reception(m, e.CorrelationId);
        using var portee = portees.CreateScope();
        var db = portee.ServiceProvider.GetRequiredService<BaseDonnees>();
        await using var tx = await db.Database.BeginTransactionAsync(arret);
        var nouveau = await db.Database.ExecuteSqlAsync(
            $"insert into evenement_traite (event_id, traite_le) values ({e.EventId}, now()) on conflict do nothing", arret);
        if (nouveau == 0)
        {
            log.LogDebug("Événement {Id} déjà traité, ignoré", e.EventId);
            return;
        }
        await portee.ServiceProvider.GetRequiredService<ITraitement>().Traiter(m.Topic, e, arret);
        await db.SaveChangesAsync(arret);
        await tx.CommitAsync(arret);
    }

    private async Task<bool> EnvoyerAuDlt(ConsumeResult<string, string> m, CancellationToken arret)
    {
        try
        {
            await producteur.ProduceAsync(m.Topic + SuffixeDlt, new Message<string, string> { Key = m.Message.Key, Value = m.Message.Value }, arret);
            return true;
        }
        catch (KafkaException)
        {
            return false;
        }
    }
}

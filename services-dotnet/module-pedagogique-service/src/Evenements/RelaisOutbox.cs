using System.Text.Json;
using Confluent.Kafka;
using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Donnees;

namespace SmartFaculty.Pedagogique.Evenements;

/// <summary>
/// Envoie l'outbox à Kafka. En cas d'arrêt entre l'envoi et le marquage, l'événement repart :
/// livraison "au moins une fois", d'où des consommateurs idempotents.
/// </summary>
public sealed class RelaisOutbox(IServiceScopeFactory portees, IProducer<string, string> producteur, ILogger<RelaisOutbox> log)
    : BackgroundService
{
    private bool _brokerIndisponible;

    protected override async Task ExecuteAsync(CancellationToken arret)
    {
        while (!arret.IsCancellationRequested)
        {
            try
            {
                await Relayer(arret);
            }
            catch (Exception ex) when (ex is not OperationCanceledException)
            {
                if (!_brokerIndisponible)
                {
                    log.LogWarning("Envoi à Kafka impossible, les événements attendent dans l'outbox : {Message}", ex.Message);
                }
                _brokerIndisponible = true;
            }
            await Task.Delay(TimeSpan.FromMilliseconds(300), arret).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
        }
    }

    private async Task Relayer(CancellationToken arret)
    {
        using var portee = portees.CreateScope();
        var db = portee.ServiceProvider.GetRequiredService<BaseDonnees>();
        await using var tx = await db.Database.BeginTransactionAsync(arret);
        // Un seul relais à la fois, même avec plusieurs instances : l'ordre est conservé
        if (!await db.Database.SqlQuery<bool>($"select pg_try_advisory_xact_lock(7302) as \"Value\"").SingleAsync(arret))
        {
            return;
        }
        var lot = await db.Outbox.Where(o => o.PublieLe == null).OrderBy(o => o.Id).Take(50).ToListAsync(arret);
        try
        {
            foreach (var o in lot)
            {
                // Clé = aggregateId : même partition, donc ordre conservé pour un même agrégat
                var message = new Message<string, string> { Key = o.AggregateId.ToString(), Value = o.Contenu };
                using var trace = Traces.Envoi(o.Topic, JsonDocument.Parse(o.Contenu).RootElement.GetProperty("correlationId").GetString()!, message);
                await producteur.ProduceAsync(o.Topic, message, arret);
                o.PublieLe = DateTimeOffset.UtcNow;
                _brokerIndisponible = false;
            }
        }
        finally
        {
            await db.SaveChangesAsync(CancellationToken.None); // conserve ce qui a déjà été envoyé
            await tx.CommitAsync(CancellationToken.None);
        }
    }
}

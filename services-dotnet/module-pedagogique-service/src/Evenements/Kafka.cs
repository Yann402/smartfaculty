using Confluent.Kafka;
using Confluent.Kafka.Admin;

namespace SmartFaculty.Pedagogique.Evenements;

/// <summary>Active la communication par événements quand KAFKA_ACTIF=true (V2).</summary>
public static class Kafka
{
    /// <summary>Topics dont ce service est propriétaire. Les tâches IA expirent (7 jours), les états sont compactés.</summary>
    private static readonly (string Nom, string Conservation)[] Proprietaire = [("ai.requests", "delete"), ("pedagogique.events", "compact")];

    public static bool Actif(IConfiguration config) => config.GetValue<bool>("KAFKA_ACTIF");

    public static void AjouterEvenements<TTraitement>(this IServiceCollection services, IConfiguration config)
        where TTraitement : class, ITraitement
    {
        if (!Actif(config))
        {
            services.AddScoped<IPublication, SansPublication>();
            return;
        }
        services.AddScoped<IPublication, PublicationOutbox>();
        services.AddScoped<ITraitement, TTraitement>();
        services.AddSingleton(_ => new ProducerBuilder<string, string>(new ProducerConfig
        {
            BootstrapServers = config["KAFKA_SERVERS"], Acks = Acks.All, EnableIdempotence = true, MessageTimeoutMs = 10_000
        }).Build());
        services.AddHostedService<CreationTopics>();
        services.AddHostedService<RelaisOutbox>();
        services.AddHostedService<Consommateur>();
    }

    private sealed class CreationTopics(IServiceScopeFactory portees, IConfiguration config, ILogger<CreationTopics> log) : BackgroundService
    {
        /// <summary>Réessaie jusqu'à la réussite : si Kafka répond trop tard au démarrage, les topics seront créés ensuite.</summary>
        protected override async Task ExecuteAsync(CancellationToken arret)
        {
            await Task.Yield();
            string[] consommes;
            using (var portee = portees.CreateScope())
            {
                consommes = [.. portee.ServiceProvider.GetRequiredService<ITraitement>().Topics];
            }
            using var admin = new AdminClientBuilder(new AdminClientConfig { BootstrapServers = config["KAFKA_SERVERS"] }).Build();
            // Les topics consommés sont aussi déclarés : l'ordre de démarrage des services n'a plus d'importance
            var restants = Proprietaire.Select(t => Topic(t.Nom, 3, t.Conservation))
                .Concat(consommes.Select(t => Topic(t, 3, t.StartsWith("ai.") ? "delete" : "compact")))
                .Concat(consommes.Select(t => Topic(t + Consommateur.SuffixeDlt, 1, "delete"))).ToList();
            while (restants.Count > 0 && !arret.IsCancellationRequested)
            {
                foreach (var t in restants.ToList())
                {
                    try
                    {
                        await admin.CreateTopicsAsync([t], new CreateTopicsOptions { RequestTimeout = TimeSpan.FromSeconds(10) });
                        restants.Remove(t);
                    }
                    catch (CreateTopicsException ex) when (ex.Results.All(r => r.Error.Code == ErrorCode.TopicAlreadyExists))
                    {
                        restants.Remove(t);
                    }
                    catch (KafkaException ex)
                    {
                        log.LogWarning("Topic {Topic} pas encore créé, nouvel essai dans 10 s : {Raison}", t.Name, ex.Error.Reason);
                        break;
                    }
                }
                if (restants.Count > 0)
                {
                    await Task.Delay(TimeSpan.FromSeconds(10), arret).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
                }
            }
        }

        private static TopicSpecification Topic(string nom, int partitions, string conservation) => new()
        {
            Name = nom, NumPartitions = partitions, ReplicationFactor = 1, Configs = new() { ["cleanup.policy"] = conservation }
        };
    }
}

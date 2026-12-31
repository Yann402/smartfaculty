using System.Diagnostics;
using System.Text;
using Confluent.Kafka;
using OpenTelemetry.Resources;
using OpenTelemetry.Trace;

namespace SmartFaculty.Pedagogique.Commun;

/// <summary>Traces OpenTelemetry : HTTP automatiquement, Kafka ici. Rien n'est envoyé sans OTLP_ENDPOINT.</summary>
public static class Traces
{
    private const string Contexte = "traceparent"; // en-tête standard W3C, le même que les services Java
    private static readonly ActivitySource Source = new("SmartFaculty.Kafka");

    public static void AjouterTraces(this WebApplicationBuilder b)
    {
        if (b.Configuration["OTLP_ENDPOINT"] is not { Length: > 0 } adresse)
        {
            return;
        }
        b.Services.AddOpenTelemetry()
            .ConfigureResource(r => r.AddService("module-pedagogique-service"))
            .WithTracing(t => t.AddSource(Source.Name)
                .AddAspNetCoreInstrumentation(o => o.Filter = http => http.Request.Path != "/health" && http.Request.Path != "/metrics")
                .AddHttpClientInstrumentation()
                .AddOtlpExporter(o => o.Endpoint = new Uri(adresse)));
    }

    /// <summary>Trace d'un envoi. Le contexte voyage dans les en-têtes du message.</summary>
    public static Activity? Envoi(string topic, string correlationId, Message<string, string> message)
    {
        var a = Source.StartActivity(topic + " send", ActivityKind.Producer);
        a?.SetTag("messaging.system", "kafka").SetTag("correlationId", correlationId);
        if (a?.Id is { } id)
        {
            message.Headers = new Headers { { Contexte, Encoding.ASCII.GetBytes(id) } };
        }
        return a;
    }

    /// <summary>Trace d'un traitement, rattachée à celle du producteur quand il en a transmis une.</summary>
    public static Activity? Reception(ConsumeResult<string, string> m, string correlationId)
    {
        var parent = m.Message.Headers is { } h && h.TryGetLastBytes(Contexte, out var octets) ? Encoding.ASCII.GetString(octets) : null;
        return Source.StartActivity(m.Topic + " process", ActivityKind.Consumer, parent)
            ?.SetTag("messaging.system", "kafka").SetTag("correlationId", correlationId);
    }
}

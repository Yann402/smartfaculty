using System.IdentityModel.Tokens.Jwt;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Net.Sockets;
using System.Security.Claims;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using Confluent.Kafka;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc.Testing;
using Microsoft.IdentityModel.Tokens;
using Testcontainers.Kafka;
using Testcontainers.PostgreSql;

namespace SmartFaculty.Pedagogique.Tests;

/// <summary>Faux serveur HTTP : la réponse est choisie par le test.</summary>
public sealed class FauxServeur : IDisposable
{
    private readonly HttpListener _ecoute = new();
    public string Url { get; }
    public List<(string Methode, string Chemin, string Corps, WebHeaderCollection Entetes)> Appels { get; } = [];
    public Func<string, (int Statut, string Corps)> Repondre { get; set; } = _ => (404, "{}");
    public int DelaiMs { get; set; }

    public FauxServeur()
    {
        var libre = new TcpListener(IPAddress.Loopback, 0); // le système choisit un port libre
        libre.Start();
        Url = "http://localhost:" + ((IPEndPoint)libre.LocalEndpoint).Port;
        libre.Stop();
        _ecoute.Prefixes.Add(Url + "/");
        _ecoute.Start();
        _ = Task.Run(async () =>
        {
            while (_ecoute.IsListening)
            {
                HttpListenerContext c;
                try { c = await _ecoute.GetContextAsync(); } catch { return; }
                _ = Task.Run(async () =>
                {
                    var corps = await new StreamReader(c.Request.InputStream).ReadToEndAsync();
                    lock (Appels) Appels.Add((c.Request.HttpMethod, c.Request.RawUrl!, corps, (WebHeaderCollection)c.Request.Headers));
                    var (statut, texte) = Repondre(c.Request.RawUrl!);
                    await Task.Delay(DelaiMs);
                    try
                    {
                        c.Response.StatusCode = statut;
                        c.Response.ContentType = "application/json";
                        await c.Response.OutputStream.WriteAsync(Encoding.UTF8.GetBytes(texte));
                        c.Response.Close();
                    }
                    catch (Exception) { /* client déjà parti */ }
                });
            }
        });
    }

    public void Dispose() => _ecoute.Close();
}

/// <summary>Fabrique de vrais jetons RS256 : la validation JWT du service est réellement exercée.</summary>
public static class Jetons
{
    private static readonly RsaSecurityKey Cle = new(RSA.Create(2048)) { KeyId = "test" };
    private static readonly RsaSecurityKey ClePirate = new(RSA.Create(2048)) { KeyId = "test" };

    public static string Jwks()
    {
        var p = Cle.Rsa.ExportParameters(false);
        return JsonSerializer.Serialize(new { keys = new[] { new { kty = "RSA", use = "sig", alg = "RS256", kid = "test",
            n = Base64UrlEncoder.Encode(p.Modulus), e = Base64UrlEncoder.Encode(p.Exponent) } } });
    }

    public static string Creer(string nom, string role, Guid? faculte = null, Guid? filiere = null, Guid? professeur = null,
        string audience = "smartfaculty-api", bool pirate = false, int minutes = 10)
    {
        var claims = new List<Claim> { new("sub", nom), new("roles", role) };
        if (faculte is { } f) claims.Add(new("facultes", f.ToString()));
        if (filiere is { } l) claims.Add(new("filieres", l.ToString()));
        if (professeur is { } p) claims.Add(new("professeur_id", p.ToString()));
        return new JwtSecurityTokenHandler().WriteToken(new JwtSecurityToken("http://localhost:9000", audience, claims,
            DateTime.UtcNow.AddMinutes(-30), DateTime.UtcNow.AddMinutes(minutes),
            new SigningCredentials(pirate ? ClePirate : Cle, SecurityAlgorithms.RsaSha256)));
    }
}

/// <summary>Service complet sur un vrai PostgreSQL, avec ou sans Kafka.</summary>
public class Application : IAsyncLifetime
{
    private readonly PostgreSqlContainer _postgres = new PostgreSqlBuilder("postgres:17-alpine").Build();
    private readonly KafkaContainer? _kafka;
    private readonly FauxServeur _identite = new() { Repondre = _ => (200, Jetons.Jwks()) };
    private WebApplicationFactory<Program> _usine = null!;
    protected Dictionary<string, string> Reglages { get; } = [];

    protected Application(bool kafka) => _kafka = kafka ? new KafkaBuilder("apache/kafka:4.1.2").Build() : null;

    public async Task InitializeAsync()
    {
        await _postgres.StartAsync();
        if (_kafka is not null)
        {
            await _kafka.StartAsync();
            Reglages["KAFKA_ACTIF"] = "true";
            Reglages["KAFKA_SERVERS"] = _kafka.GetBootstrapAddress();
        }
        Reglages["DB_CONNEXION"] = _postgres.GetConnectionString();
        Reglages["OIDC_JWKS_URI"] = _identite.Url + "/jwks";
        _usine = new WebApplicationFactory<Program>().WithWebHostBuilder(b =>
        {
            foreach (var (c, v) in Reglages) b.UseSetting(c, v);
        });
        _usine.CreateClient().Dispose();
    }

    public async Task DisposeAsync()
    {
        await _usine.DisposeAsync();
        await _postgres.DisposeAsync();
        if (_kafka is not null) await _kafka.DisposeAsync();
        _identite.Dispose();
    }

    public Client Client(string? jeton)
    {
        var c = _usine.CreateClient();
        if (jeton is not null) c.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", jeton);
        return new Client(c);
    }

    public async Task Envoyer(string topic, Guid cle, string message)
    {
        using var p = new ProducerBuilder<string, string>(new ProducerConfig { BootstrapServers = _kafka!.GetBootstrapAddress() }).Build();
        await p.ProduceAsync(topic, new Message<string, string> { Key = cle.ToString(), Value = message });
    }

    /// <summary>Lit un topic depuis le début jusqu'à trouver "nombre" messages pour la clé, ou jusqu'au délai.</summary>
    public List<string> Lire(string topic, Guid cle, int nombre, int secondes = 25)
    {
        using var c = new ConsumerBuilder<string, string>(new ConsumerConfig
        {
            BootstrapServers = _kafka!.GetBootstrapAddress(), GroupId = Guid.NewGuid().ToString(), AutoOffsetReset = AutoOffsetReset.Earliest
        }).Build();
        c.Subscribe(topic);
        var recus = new List<string>();
        var fin = DateTime.UtcNow.AddSeconds(secondes);
        while (recus.Count < nombre && DateTime.UtcNow < fin)
        {
            if (c.Consume(TimeSpan.FromMilliseconds(300)) is { } m && m.Message.Key == cle.ToString()) recus.Add(m.Message.Value);
        }
        c.Close();
        return recus;
    }

    public static string Evenement(string type, Guid agregat, long version, object payload, Guid? id = null) => JsonSerializer.Serialize(new
    {
        eventId = id ?? Guid.NewGuid(), eventType = type, schemaVersion = 1, aggregateId = agregat, aggregateVersion = version,
        occurredAt = DateTimeOffset.UtcNow, correlationId = "test", payload
    });

    public static async Task VerifierContrat(string schema, string message)
    {
        var racine = new DirectoryInfo(AppContext.BaseDirectory);
        while (!Directory.Exists(Path.Combine(racine!.FullName, "contracts"))) racine = racine.Parent;
        var s = await NJsonSchema.JsonSchema.FromFileAsync(Path.Combine(racine.FullName, "contracts/evenements", schema));
        Assert.Empty(s.Validate(message));
    }

    public static async Task Attendre(Func<Task<bool>> condition, int secondes = 30)
    {
        var fin = DateTime.UtcNow.AddSeconds(secondes);
        while (!await condition())
        {
            Assert.True(DateTime.UtcNow < fin, "délai dépassé");
            await Task.Delay(150);
        }
    }
}

public sealed class Client(HttpClient http)
{
    public Task<(int Statut, JsonElement Corps)> Get(string url) => Envoyer(HttpMethod.Get, url, null, null);
    public Task<(int Statut, JsonElement Corps)> Post(string url, object? corps = null, Guid? cle = null) => Envoyer(HttpMethod.Post, url, corps, cle);
    public Task<(int Statut, JsonElement Corps)> Put(string url, object corps) => Envoyer(HttpMethod.Put, url, corps, null);
    public Task<(int Statut, JsonElement Corps)> Patch(string url, object? corps = null) => Envoyer(HttpMethod.Patch, url, corps, null);

    private async Task<(int, JsonElement)> Envoyer(HttpMethod methode, string url, object? corps, Guid? cle)
    {
        using var q = new HttpRequestMessage(methode, url);
        if (corps is not null) q.Content = JsonContent.Create(corps);
        if (cle is not null) q.Headers.Add("Idempotency-Key", cle.ToString());
        using var r = await http.SendAsync(q);
        var texte = await r.Content.ReadAsStringAsync();
        return ((int)r.StatusCode, texte.Length == 0 ? default : JsonSerializer.Deserialize<JsonElement>(texte));
    }
}

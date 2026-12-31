using Microsoft.EntityFrameworkCore;
using SmartFaculty.Ia.Donnees;

namespace SmartFaculty.Ia.Generation;

/// <summary>Ajoute les modèles et prompts livrés avec l'application, sans écraser les choix de l'administrateur.</summary>
public class Initialisation(IServiceScopeFactory portees, IConfiguration config) : IHostedService
{
    public async Task StartAsync(CancellationToken ct)
    {
        using var portee = portees.CreateScope();
        var db = portee.ServiceProvider.GetRequiredService<BaseDonnees>();
        var connus = await db.Modeles.Select(m => m.Id).ToListAsync(ct);
        var livres = Modeles().ToList();
        db.Modeles.AddRange(livres.Where(m => !connus.Contains(m.Id)));
        await RetirerAnciens(db, livres, ct);
        var prompts = await db.Prompts.Select(p => p.Id).ToListAsync(ct);
        db.Prompts.AddRange(Prompts.Initiaux().Where(p => !prompts.Contains(p.Id)));
        await db.SaveChangesAsync(ct);
    }

    public Task StopAsync(CancellationToken ct) => Task.CompletedTask;

    /// <summary>Met à jour une base créée par une version précédente. Un modèle déjà utilisé est gardé pour l'historique, mais masqué.</summary>
    private static async Task RetirerAnciens(BaseDonnees db, List<ModeleIa> livres, CancellationToken ct)
    {
        foreach (var m in await db.Modeles.ToListAsync(ct))
        {
            var livre = livres.FirstOrDefault(l => l.Id == m.Id);
            m.ReferenceSecret = livre?.ReferenceSecret ?? "MODELE_RETIRE";
            m.Nom = livre?.Nom ?? m.Nom;
        }
    }

    /// <summary>ReferenceSecret nomme la variable qui rend le modèle utilisable. Sans elle, il n'apparaît nulle part.</summary>
    private IEnumerable<ModeleIa> Modeles()
    {
        const string openRouter = "https://openrouter.ai/api/v1";
        yield return new() { Id = "nemotron", Nom = "NVIDIA Nemotron", Fournisseur = TypeFournisseur.OPENAI, Endpoint = openRouter, Modele = config["OPENROUTER_MODELE"] ?? "nvidia/nemotron-3.5-super-vl:free", ReferenceSecret = "OPENROUTER_API_KEY", MaxTokens = 16000, Actif = true };
        yield return new() { Id = "gemini", Nom = "Google Gemini", Fournisseur = TypeFournisseur.GEMINI, Endpoint = "https://generativelanguage.googleapis.com/v1beta", Modele = config["GEMINI_MODELE"] ?? "gemini-flash-latest", ReferenceSecret = "GEMINI_API_KEY", MaxTokens = 16000, Actif = true };
        yield return new() { Id = "openai", Nom = "OpenAI", Fournisseur = TypeFournisseur.OPENAI, Endpoint = "https://api.openai.com/v1", Modele = config["OPENAI_MODELE"] ?? "a-configurer", ReferenceSecret = "OPENAI_API_KEY", Actif = false };
        yield return new() { Id = "ollama", Nom = "Ollama (local)", Fournisseur = TypeFournisseur.OLLAMA, Endpoint = config["OLLAMA_URL"] ?? "", Modele = config["OLLAMA_MODELE"] ?? "llama3.2", ReferenceSecret = "OLLAMA_URL", Actif = false };
        yield return new() { Id = "simule", Nom = "Simulé (hors ligne)", Fournisseur = TypeFournisseur.SIMULE, Endpoint = "local", Modele = "simule-v1", ReferenceSecret = "IA_SIMULATION", Actif = true };
    }
}

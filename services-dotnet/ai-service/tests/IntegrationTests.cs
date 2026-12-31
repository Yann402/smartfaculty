using System.Text.Json;

namespace SmartFaculty.Ia.Tests;

/// <summary>Un faux fournisseur au format OpenAI est branché à la place d'Ollama pour compter les appels réels.</summary>
public class ApplicationV1 : Application
{
    public FauxServeur Llm { get; } = new();

    public ApplicationV1() : base(kafka: false)
    {
        Reglages["SIMULATION_DELAI_MS"] = "50";
        Reglages["IA_QUOTA_JOUR"] = "5";
        Reglages["OLLAMA_URL"] = Llm.Url;
        Reglages["IA_SIMULATION"] = "oui";
        Reglages["IA_DELAI_SECONDES"] = "2";
    }
}

public class ApplicationV2 : Application
{
    public ApplicationV2() : base(kafka: true)
    {
        Reglages["SIMULATION_DELAI_MS"] = "50";
        Reglages["IA_SIMULATION"] = "oui";
    }
}

public class GenerationHttpTests(ApplicationV1 app) : IClassFixture<ApplicationV1>
{
    private static object Demande(string sujet = "Deep Learning", string modele = "simule", string type = "CHAPTER_PLAN") =>
        new { type, modelId = modele, parametres = new { sujet, niveau = "Master 2", langue = "fr", volumeHoraire = 24 } };

    private Client Enseignant(string? nom = null) => app.Client(Jetons.Creer(nom ?? Guid.NewGuid().ToString(), "ENSEIGNANT"));

    private static async Task<JsonElement> Terminee(Client c, string id)
    {
        JsonElement job = default;
        await Application.Attendre(async () =>
        {
            (_, job) = await c.Get("/api/ai/generations/" + id);
            return job.GetProperty("statut").GetString() is "COMPLETED" or "FAILED";
        });
        return job;
    }

    [Fact]
    public async Task Demande_acceptee_puis_resultat_conforme()
    {
        var c = Enseignant();
        var (statut, job) = await c.Post("/api/ai/generations", Demande());
        Assert.Equal(202, statut);
        var id = job.GetProperty("id").GetString()!;
        Assert.Equal("COMPLETED", (await Terminee(c, id)).GetProperty("statut").GetString());
        var (_, r) = await c.Get($"/api/ai/generations/{id}/resultat");
        Assert.Equal(4, r.GetProperty("contenu").GetProperty("chapitres").GetArrayLength());

        var (s2, regen) = await c.Post($"/api/ai/generations/{id}/regeneration", new { instructions = "plus court" });
        Assert.Equal(202, s2);
        Assert.Equal(id, regen.GetProperty("jobPrecedentId").GetString());
    }

    [Fact]
    public async Task Meme_cle_d_idempotence_une_seule_tache()
    {
        var c = Enseignant();
        var cle = Guid.NewGuid();
        var (_, a) = await c.Post("/api/ai/generations", Demande(), cle);
        var (_, b) = await c.Post("/api/ai/generations", Demande(), cle);
        Assert.Equal(a.GetProperty("id").GetString(), b.GetProperty("id").GetString());
        var (_, historique) = await c.Get("/api/ai/generations");
        Assert.Equal(1, historique.GetArrayLength());
    }

    [Theory]
    [InlineData("[panne]", "ERREUR_FOURNISSEUR")]
    [InlineData("[invalide]", "SORTIE_INVALIDE")]
    public async Task Echec_visible_et_resultat_non_livre(string sujet, string code)
    {
        var c = Enseignant();
        var (_, job) = await c.Post("/api/ai/generations", Demande(sujet));
        var id = job.GetProperty("id").GetString()!;
        Assert.Equal(code, (await Terminee(c, id)).GetProperty("erreurCode").GetString());
        Assert.Equal(409, (await c.Get($"/api/ai/generations/{id}/resultat")).Statut);
    }

    [Fact]
    public async Task Delai_depasse_un_seul_appel_donc_pas_de_double_facturation()
    {
        var admin = app.Client(Jetons.Creer("admin", "ADMIN_GLOBAL"));
        await admin.Patch("/api/ai/models/ollama", new { actif = true });
        app.Llm.DelaiMs = 4000;
        var c = Enseignant();
        var (_, job) = await c.Post("/api/ai/generations", Demande(modele: "ollama"));
        Assert.Equal("DELAI_DEPASSE", (await Terminee(c, job.GetProperty("id").GetString()!)).GetProperty("erreurCode").GetString());
        Assert.Single(app.Llm.Appels);
    }

    [Fact]
    public async Task Quota_par_utilisateur()
    {
        var c = Enseignant();
        for (var i = 0; i < 5; i++) Assert.Equal(202, (await c.Post("/api/ai/generations", Demande())).Statut);
        var (statut, corps) = await c.Post("/api/ai/generations", Demande());
        Assert.Equal((429, "QUOTA_ATTEINT"), (statut, corps.GetProperty("code").GetString()));
    }

    [Fact]
    public async Task Droits_et_cloisonnement()
    {
        var auteur = Enseignant();
        var (_, job) = await auteur.Post("/api/ai/generations", Demande());
        Assert.Equal(404, (await Enseignant().Get("/api/ai/generations/" + job.GetProperty("id").GetString())).Statut);
        var etudiant = app.Client(Jetons.Creer("e", "ETUDIANT"));
        Assert.Equal(403, (await etudiant.Post("/api/ai/generations", Demande())).Statut);
        Assert.Equal(403, (await auteur.Patch("/api/ai/models/openai", new { actif = true })).Statut);
    }

    [Fact]
    public async Task Modele_sans_cle_ni_propose_ni_utilisable()
    {
        var c = Enseignant();
        var (_, modeles) = await c.Get("/api/ai/models");
        Assert.DoesNotContain(modeles.EnumerateArray(), m => m.GetProperty("id").GetString() == "nemotron");
        Assert.Equal(409, (await c.Post("/api/ai/generations", Demande(modele: "nemotron"))).Statut);
        var (_, tous) = await app.Client(Jetons.Creer("admin", "ADMIN_GLOBAL")).Get("/api/ai/models");
        Assert.Equal(["ollama", "simule"], tous.EnumerateArray().Select(m => m.GetProperty("id").GetString()).Order());
    }

    [Fact]
    public async Task Jetons_invalides_refuses()
    {
        Assert.Equal(401, (await app.Client(null).Get("/api/ai/models")).Statut);
        Assert.Equal(401, (await app.Client(Jetons.Creer("x", "ADMIN_GLOBAL", pirate: true)).Get("/api/ai/models")).Statut);
        Assert.Equal(401, (await app.Client(Jetons.Creer("x", "ADMIN_GLOBAL", audience: "autre")).Get("/api/ai/models")).Statut);
        Assert.Equal(401, (await app.Client(Jetons.Creer("x", "ADMIN_GLOBAL", minutes: -5)).Get("/api/ai/models")).Statut);
    }

    [Fact]
    public async Task Entree_invalide_400_avec_les_champs()
    {
        var (statut, corps) = await Enseignant().Post("/api/ai/generations", new { modelId = "simule" });
        Assert.Equal((400, "ENTREE_INVALIDE"), (statut, corps.GetProperty("code").GetString()));
    }
}

public class GenerationKafkaTests(ApplicationV2 app) : IClassFixture<ApplicationV2>
{
    private static object Payload(string modele) => new
    {
        type = "QUIZ", modelId = modele, demandeurId = "prof", cibleId = Guid.NewGuid(), parametres = new { sujet = "Deep Learning", chapitre = "CNN" }
    };

    [Fact]
    public async Task Demande_dupliquee_un_seul_resultat_conforme_au_contrat()
    {
        var id = Guid.NewGuid();
        await app.Envoyer("ai.requests", id, Application.Evenement("ContentGenerationRequested", id, 0, Payload("simule")));
        await app.Envoyer("ai.requests", id, Application.Evenement("ContentGenerationRequested", id, 0, Payload("simule"))); // autre eventId, même tâche
        var recus = app.Lire("ai.results", id, 2, 12);
        Assert.Single(recus);
        Assert.Contains("ContentGenerationCompleted", recus[0]);
        await Application.VerifierContrat("ai-result.schema.json", recus[0]);
    }

    [Fact]
    public async Task Modele_indisponible_le_demandeur_est_prevenu()
    {
        var id = Guid.NewGuid();
        await app.Envoyer("ai.requests", id, Application.Evenement("ContentGenerationRequested", id, 0, Payload("nemotron")));
        var recu = Assert.Single(app.Lire("ai.results", id, 1));
        Assert.Contains("MODELE_INDISPONIBLE", recu);
        await Application.VerifierContrat("ai-result.schema.json", recu);
    }

    [Fact]
    public async Task Message_illisible_au_dlt()
    {
        var cle = Guid.NewGuid();
        await app.Envoyer("ai.requests", cle, "{pas du json");
        Assert.Single(app.Lire("ai.requests.ia.dlt", cle, 1));
    }
}

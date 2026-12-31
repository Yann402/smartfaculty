using System.Text.Json;
using SmartFaculty.Pedagogique.Contenus;

namespace SmartFaculty.Pedagogique.Tests;

public class GraphePrerequisTests
{
    private static readonly Guid A = Guid.NewGuid(), B = Guid.NewGuid(), C = Guid.NewGuid();

    [Fact]
    public void Detecte_les_cycles_directs_et_indirects()
    {
        Assert.True(GraphePrerequis.CreeUnCycle(A, A, []));
        Assert.True(GraphePrerequis.CreeUnCycle(A, B, [(B, C), (C, A)]));
        Assert.False(GraphePrerequis.CreeUnCycle(A, B, [(A, C), (B, C)]));
    }
}

public class ApplicationV1 : Application
{
    public FauxServeur Java { get; } = new();

    public ApplicationV1() : base(kafka: false)
    {
        Reglages["FILIERE_URL"] = Reglages["ENSEIGNEMENT_URL"] = Reglages["IA_URL"] = Java.Url;
    }
}

public class ApplicationV2() : Application(kafka: true);

public class VersionHttpTests(ApplicationV1 app) : IClassFixture<ApplicationV1>
{
    [Fact]
    public async Task Panne_503_absence_404_et_jeton_transmis()
    {
        var c = app.Client(Jetons.Creer("admin", "ADMIN_GLOBAL"));
        app.Java.Repondre = _ => (404, "{}");
        var (absent, corps) = await c.Post("/api/modules-pedagogiques", new { moduleId = Guid.NewGuid() });
        Assert.Equal((404, "MODULE_INTROUVABLE"), (absent, corps.GetProperty("code").GetString()));
        Assert.StartsWith("Bearer ", app.Java.Appels[0].Entetes["Authorization"]);

        app.Java.Repondre = _ => (500, "{}");
        var (panne, corps2) = await c.Post("/api/modules-pedagogiques", new { moduleId = Guid.NewGuid() });
        Assert.Equal((503, "SERVICE_INDISPONIBLE"), (panne, corps2.GetProperty("code").GetString()));
    }
}

/// <summary>Parcours complet en V2 : projections, génération par événements, révision, publication, lecture étudiante.</summary>
public class ParcoursKafkaTests(ApplicationV2 app) : IClassFixture<ApplicationV2>
{
    private readonly Guid _faculte = Guid.NewGuid(), _filiere = Guid.NewGuid(), _module = Guid.NewGuid(), _prof = Guid.NewGuid();

    private Client Enseignant(Guid? prof = null) => app.Client(Jetons.Creer("prof", "ENSEIGNANT", _faculte, null, prof ?? _prof));
    private Client Etudiant(Guid? filiere = null) => app.Client(Jetons.Creer("etudiant", "ETUDIANT", _faculte, filiere ?? _filiere));

    private async Task<string> EspaceAvecDroits()
    {
        await app.Envoyer("module.events", _module, Application.Evenement("ModuleCreated", _module, 0,
            new { code = "DL", intitule = "Deep Learning", semestreId = Guid.NewGuid(), filiereId = _filiere, faculteId = _faculte, statut = "ACTIF" }));
        await Affecter(0, "ACTIVE");
        JsonElement cree = default;
        await Application.Attendre(async () =>
        {
            (var s, cree) = await Enseignant().Post("/api/modules-pedagogiques", new { moduleId = _module, niveau = "Master 2" });
            return s == 201;
        });
        return "/api/modules-pedagogiques/" + cree.GetProperty("id").GetString();
    }

    private readonly Guid _enseignement = Guid.NewGuid();

    private Task Affecter(long version, string statut) => app.Envoyer("enseignement.events", _enseignement, Application.Evenement("EnseignementUpdated",
        _enseignement, version, new { moduleId = _module, professeurId = _prof, statut }));

    [Fact]
    public async Task Du_plan_genere_a_la_lecture_par_l_etudiant()
    {
        var url = await EspaceAvecDroits();
        var c = Enseignant();
        var (statut, d) = await c.Post(url + "/generations", new { type = "CHAPTER_PLAN", modelId = "simule", volumeHoraire = 24 });
        Assert.Equal(202, statut);
        var demande = Guid.Parse(d.GetProperty("id").GetString()!);
        var envoye = Assert.Single(app.Lire("ai.requests", demande, 1));
        await Application.VerifierContrat("ai-request.schema.json", envoye);

        // Résultat reçu deux fois : un seul effet
        var resultat = Application.Evenement("ContentGenerationCompleted", demande, 1, new
        {
            type = "CHAPTER_PLAN", modelId = "simule",
            contenu = new { description = "Plan", chapitres = new[] { new { titre = "Introduction", description = "Bases", sections = new[] { "Notions" } } } }
        });
        await app.Envoyer("ai.results", demande, resultat);
        await app.Envoyer("ai.results", demande, resultat);
        await Application.Attendre(async () => (await c.Get($"{url}/generations/{demande}")).Corps.GetProperty("statut").GetString() == "TERMINEE");
        Assert.Equal(0, (await c.Get(url)).Corps.GetProperty("chapitres").GetArrayLength()); // rien n'entre sans l'enseignant

        var (_, detail) = await c.Post($"{url}/generations/{demande}/application", new { });
        Assert.Equal(1, detail.GetProperty("elementsAReviser").GetInt32());
        Assert.Equal(409, (await c.Post($"{url}/generations/{demande}/application", new { })).Statut);
        var chapitre = detail.GetProperty("chapitres")[0].GetProperty("id").GetString();
        await c.Post($"/api/chapitres/{chapitre}/activites", new { type = "TD", titre = "TD 1", contenu = "Énoncé", corrige = "SOLUTION-SECRETE" });

        Assert.Equal(404, (await Etudiant().Get(url + "/version-publiee")).Statut); // brouillon invisible
        Assert.Equal("TRANSITION_INTERDITE", (await c.Post(url + "/publication")).Corps.GetProperty("code").GetString());
        Assert.Equal(200, (await c.Post(url + "/soumission")).Statut);
        Assert.Equal("REVISION_INCOMPLETE", (await c.Post(url + "/publication")).Corps.GetProperty("code").GetString());
        await c.Patch($"/api/chapitres/{chapitre}/revision"); // relire garde l'état EN_REVISION
        Assert.Equal(200, (await c.Post(url + "/publication")).Statut);

        var (lu, publiee) = await Etudiant().Get(url + "/version-publiee");
        Assert.Equal((200, 1), (lu, publiee.GetProperty("version").GetInt32()));
        Assert.Contains("TD 1", publiee.GetRawText());
        Assert.DoesNotContain("SOLUTION-SECRETE", publiee.GetRawText());
        Assert.Equal(403, (await Etudiant().Get(url)).Statut);
        Assert.Equal(404, (await Etudiant(Guid.NewGuid()).Get(url + "/version-publiee")).Statut);

        // Modifier après publication : l'étudiant garde la version 1 jusqu'à la prochaine publication
        await c.Put($"/api/chapitres/{chapitre}", new { titre = "Titre modifié" });
        Assert.DoesNotContain("Titre modifié", (await Etudiant().Get(url + "/version-publiee")).Corps.GetRawText());
        await c.Post(url + "/soumission");
        await c.Post(url + "/publication");
        Assert.Contains("Titre modifié", (await Etudiant().Get(url + "/version-publiee")).Corps.GetRawText());

        var publies = app.Lire("pedagogique.events", Guid.Parse(url.Split('/')[^1]), 2);
        Assert.Equal(2, publies.Count);
        await Application.VerifierContrat("pedagogique.schema.json", publies[0]);
    }

    [Fact]
    public async Task Droits_l_affectation_ouvre_et_ferme_l_acces()
    {
        var url = await EspaceAvecDroits();
        Assert.Equal(403, (await Enseignant(Guid.NewGuid()).Get(url)).Statut);
        Assert.Equal(200, (await app.Client(Jetons.Creer("a", "ADMIN_FACULTE", _faculte)).Get(url)).Statut);
        Assert.Equal(403, (await app.Client(Jetons.Creer("a", "ADMIN_FACULTE", Guid.NewGuid())).Get(url)).Statut);
        await Affecter(2, "ANNULEE");
        await Application.Attendre(async () => (await Enseignant().Get(url)).Statut == 403);
        await Affecter(1, "ACTIVE"); // message en retard : ignoré
        await Task.Delay(1500);
        Assert.Equal(403, (await Enseignant().Get(url)).Statut);
    }

    [Fact]
    public async Task Ordre_cycles_et_ressources()
    {
        var url = await EspaceAvecDroits();
        var c = Enseignant();
        var a = (await c.Post(url + "/chapitres", new { titre = "A" })).Corps.GetProperty("id").GetString()!;
        var b = (await c.Post(url + "/chapitres", new { titre = "B" })).Corps.GetProperty("id").GetString()!;
        var (_, ordre) = await c.Put(url + "/chapitres/ordre", new { ids = new[] { b, a } });
        Assert.Equal("B", ordre.GetProperty("chapitres")[0].GetProperty("titre").GetString());
        Assert.Equal(400, (await c.Put(url + "/chapitres/ordre", new { ids = new[] { a, a } })).Statut);

        object Pre(string cible) => new { cible = "CHAPITRE", cibleId = cible, obligatoire = true, description = "requis" };
        Assert.Equal(201, (await c.Post($"/api/chapitres/{a}/prerequis", Pre(b))).Statut);
        Assert.Equal("CYCLE_PREREQUIS", (await c.Post($"/api/chapitres/{b}/prerequis", Pre(a))).Corps.GetProperty("code").GetString());

        Assert.Equal(400, (await c.Post(url + "/ressources", new { type = "LIEN", titre = "x", url = "javascript:alert(1)" })).Statut);
        Assert.Equal(201, (await c.Post(url + "/ressources", new { type = "LIEN", titre = "x", url = "https://exemple.org" })).Statut);
        Assert.Equal(409, (await c.Post("/api/modules-pedagogiques", new { moduleId = _module })).Statut);
    }

    [Fact]
    public async Task Proposition_mal_formee_refusee_une_seconde_fois_ici()
    {
        var url = await EspaceAvecDroits();
        var (_, d) = await Enseignant().Post(url + "/generations", new { type = "OBJECTIVES", modelId = "simule" });
        var demande = Guid.Parse(d.GetProperty("id").GetString()!);
        await app.Envoyer("ai.results", demande, Application.Evenement("ContentGenerationCompleted", demande, 1,
            new { type = "OBJECTIVES", modelId = "simule", contenu = new { elements = Array.Empty<object>() } }));
        await Application.Attendre(async () => (await Enseignant().Get($"{url}/generations/{demande}")).Corps.GetProperty("statut").GetString() == "ECHOUEE");
    }
}

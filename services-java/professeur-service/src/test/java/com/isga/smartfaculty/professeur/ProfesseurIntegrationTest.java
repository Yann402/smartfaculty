package com.isga.smartfaculty.professeur;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

class ProfesseurIntegrationTest extends BaseIntegrationTest {

	private final String faculte = UUID.randomUUID().toString();

	@Test
	void creationPuisRechercheMulticritere() throws Exception {
		String libelle = "IA " + UUID.randomUUID();
		String specialite = lire(post("/api/specialites", "{\"libelle\":\"%s\"}".formatted(libelle)), "$.id");
		String id = lire(creer(unique(), specialite, "2024-09-01", null), "$.id");

		var trouve = mvc.get().uri("/api/professeurs").param("faculteId", faculte).param("specialite", libelle)
				.param("statut", "ACTIF").param("q", "alaoui").exchange();
		assertThat(lire(trouve, "$.totalElements")).isEqualTo("1");
		assertThat(lire(trouve, "$.contenu[0].id")).isEqualTo(id);

		var ailleurs = mvc.get().uri("/api/professeurs").param("faculteId", UUID.randomUUID().toString()).exchange();
		assertThat(lire(ailleurs, "$.totalElements")).isEqualTo("0");
	}

	@Test
	void affiliationTerminee_exclueDeLaRechercheMaisConservee() throws Exception {
		String id = lire(creer(unique(), null, "2020-09-01", "2021-08-31"), "$.id");
		var recherche = mvc.get().uri("/api/professeurs?faculteId=" + faculte).exchange();
		assertThat(lire(recherche, "$.totalElements")).isEqualTo("0");
		var fiche = mvc.get().uri("/api/professeurs/" + id).exchange();
		assertThat(lire(fiche, "$.affiliations[0].dateFin")).isEqualTo("2021-08-31");
	}

	@Test
	void matriculeEnDoublon_409() throws Exception {
		String matricule = unique();
		assertThat(creer(matricule, null, "2024-09-01", null)).hasStatus(201);
		assertThat(creer(matricule, null, "2024-09-01", null)).hasStatus(409);
	}

	@Test
	void toutChangementAugmenteLaVersion_yComprisUneAffiliation() throws Exception {
		var cree = creer(unique(), null, "2024-09-01", null);
		String id = lire(cree, "$.id");
		String affiliation = lire(cree, "$.affiliations[0].id");
		long avant = Long.parseLong(lire(cree, "$.version"));

		var cloture = patch("/api/professeurs/" + id + "/affiliations/" + affiliation + "/cloture",
				"{\"dateFin\":\"2025-08-31\"}");
		assertThat(cloture).hasStatus(200);
		assertThat(Long.parseLong(lire(cloture, "$.version"))).isGreaterThan(avant);

		var inactif = patch("/api/professeurs/" + id + "/statut", "{\"statut\":\"INACTIF\"}");
		assertThat(lire(inactif, "$.statut")).isEqualTo("INACTIF");
	}

	@Test
	void affiliationsQuiSeChevauchent_409() throws Exception {
		String id = lire(creer(unique(), null, "2024-09-01", null), "$.id");
		var r = post("/api/professeurs/" + id + "/affiliations",
				"{\"faculteId\":\"%s\",\"dateDebut\":\"2025-01-01\"}".formatted(faculte));
		assertThat(r).hasStatus(409);
	}

	@Test
	void visibilite_selonRoleEtPerimetre() throws Exception {
		String id = lire(creer(unique(), null, "2024-09-01", null), "$.id");
		String autre = UUID.randomUUID().toString();
		assertThat(fiche(id, Jetons.adminFaculte(faculte))).isEqualTo(200);
		assertThat(fiche(id, Jetons.adminFaculte(autre))).isEqualTo(403);
		assertThat(fiche(id, Jetons.enseignant(faculte, id))).isEqualTo(200);
		assertThat(fiche(id, Jetons.enseignant(faculte, autre))).isEqualTo(403);
		assertThat(fiche(id, Jetons.etudiant(null))).isEqualTo(403);

		var liste = mvc.get().uri("/api/professeurs").with(Jetons.adminFaculte(autre)).exchange();
		assertThat(lire(liste, "$.totalElements")).isEqualTo("0");
		liste = mvc.get().uri("/api/professeurs").with(Jetons.enseignant(faculte, id)).exchange();
		assertThat(lire(liste, "$.totalElements")).isEqualTo("1");
		assertThat(mvc.get().uri("/api/professeurs").with(Jetons.etudiant(null)).exchange()).hasStatus(403);
	}

	private int fiche(String id, RequestPostProcessor utilisateur) {
		return mvc.get().uri("/api/professeurs/" + id).with(utilisateur).exchange().getResponse().getStatus();
	}

	private MvcTestResult creer(String matricule, String specialite, String debut, String fin) throws Exception {
		String grade = lire(post("/api/grades", "{\"code\":\"%s\",\"libelle\":\"Grade\"}".formatted(unique())), "$.id");
		return post("/api/professeurs", """
				{"matricule":"%s","nom":"Alaoui","prenom":"Sara","emailProfessionnel":"%s@smartfaculty.local",
				 "gradeId":"%s","specialiteIds":[%s],
				 "affiliations":[{"faculteId":"%s","dateDebut":"%s","dateFin":%s}]}"""
				.formatted(matricule, unique(), grade, specialite == null ? "" : "\"" + specialite + "\"", faculte, debut,
						fin == null ? "null" : "\"" + fin + "\""));
	}

	private static String unique() {
		return UUID.randomUUID().toString().substring(0, 12);
	}

	private MvcTestResult post(String url, String json) {
		return mvc.post().uri(url).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult patch(String url, String json) {
		return mvc.patch().uri(url).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String lire(MvcTestResult r, String chemin) throws Exception {
		return JsonPath.read(r.getResponse().getContentAsString(), chemin).toString();
	}
}

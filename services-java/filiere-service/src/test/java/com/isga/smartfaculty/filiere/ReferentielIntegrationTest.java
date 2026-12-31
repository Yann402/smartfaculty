package com.isga.smartfaculty.filiere;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

class ReferentielIntegrationTest extends BaseIntegrationTest {

	@Test
	void scenarioFilRouge_facultéJusquAuModule() throws Exception {
		String faculte = creerFaculte();
		String module = creerModule(faculte);

		var lu = mvc.get().uri("/api/modules/" + module).exchange();
		assertThat(lu).hasStatus(200);
		assertThat(lire(lu, "$.faculteId")).isEqualTo(faculte);

		var arbre = mvc.get().uri("/api/facultes/" + faculte + "/arborescence").exchange();
		assertThat(lire(arbre, "$.enfants[0].enfants[0].enfants[0].enfants[0].code")).isEqualTo("DL-S3");
	}

	@Test
	void codeEnDoublon_409AvecCodeMetierEtCorrelation() throws Exception {
		String code = code();
		post("/api/facultes", faculte(code));
		var r = post("/api/facultes", faculte(code));
		assertThat(r).hasStatus(409);
		assertThat(lire(r, "$.code")).isEqualTo("DOUBLON");
		assertThat(lire(r, "$.correlationId")).isEqualTo(r.getResponse().getHeader("X-Correlation-Id"));
	}

	@Test
	void champsInvalides_400AvecLeDetailDesChamps() throws Exception {
		var r = post("/api/facultes", "{\"code\":\"\",\"nom\":\"X\"}");
		assertThat(r).hasStatus(400);
		assertThat(lire(r, "$.champs")).contains("code").contains("ville");
	}

	@Test
	void archivage_deBasEnHautUniquement() throws Exception {
		String faculte = creerFaculte();
		String module = creerModule(faculte);
		String semestre = lire(mvc.get().uri("/api/modules/" + module).exchange(), "$.semestreId");

		var refuse = patch("/api/semestres/" + semestre + "/statut", "{\"statut\":\"ARCHIVE\"}");
		assertThat(refuse).hasStatus(409);
		assertThat(lire(refuse, "$.code")).isEqualTo("ENFANTS_ACTIFS");

		assertThat(patch("/api/modules/" + module + "/statut", "{\"statut\":\"ARCHIVE\"}")).hasStatus(200);
		assertThat(patch("/api/semestres/" + semestre + "/statut", "{\"statut\":\"ARCHIVE\"}")).hasStatus(200);

		var interdit = patch("/api/modules/" + module + "/statut", "{\"statut\":\"ACTIF\"}");
		assertThat(lire(interdit, "$.code")).isEqualTo("PARENT_ARCHIVE");
	}

	@Test
	void aucuneSuppressionPhysique_405() throws Exception {
		String module = creerModule(creerFaculte());
		assertThat(mvc.delete().uri("/api/modules/" + module).exchange()).hasStatus(405);
	}

	@Test
	void filtresEtTri() throws Exception {
		String faculte = creerFaculte();
		creerModule(faculte);
		var r = mvc.get().uri("/api/modules?faculteId=" + faculte + "&q=deep&statut=ACTIF").exchange();
		assertThat(lire(r, "$.totalElements")).isEqualTo("1");
		assertThat(mvc.get().uri("/api/modules?sort=inconnu").exchange()).hasStatus(400);
		assertThat(mvc.get().uri("/api/modules/" + UUID.randomUUID()).exchange()).hasStatus(404);
		assertThat(mvc.get().uri("/api/modules/pas-un-uuid").exchange()).hasStatus(400);
	}

	@Test
	void droits_selonRoleEtPerimetre() throws Exception {
		String mienne = creerFaculte();
		String autre = creerFaculte();
		assertThat(creerDepartement(Jetons.adminFaculte(mienne), mienne)).hasStatus(201);
		var refuse = creerDepartement(Jetons.adminFaculte(mienne), autre);
		assertThat(refuse).hasStatus(403);
		assertThat(lire(refuse, "$.code")).isEqualTo("ACCES_REFUSE");
		assertThat(creerDepartement(Jetons.etudiant(null), mienne)).hasStatus(403);
		assertThat(mvc.post().uri("/api/facultes").with(Jetons.adminFaculte(mienne)).contentType(MediaType.APPLICATION_JSON)
				.content(faculte(code())).exchange()).hasStatus(403);
	}

	@Test
	void coordinateur_limiteASaFiliere() throws Exception {
		String faculte = creerFaculte();
		String module = creerModule(faculte);
		String filiere = lire(mvc.get().uri("/api/modules/" + module).exchange(), "$.filiereId");
		String corps = "{\"statut\":\"ARCHIVE\"}";
		assertThat(mvc.patch().uri("/api/modules/" + module + "/statut")
				.with(Jetons.coordinateur(faculte, UUID.randomUUID().toString())).contentType(MediaType.APPLICATION_JSON)
				.content(corps).exchange()).hasStatus(403);
		assertThat(mvc.patch().uri("/api/modules/" + module + "/statut").with(Jetons.coordinateur(faculte, filiere))
				.contentType(MediaType.APPLICATION_JSON).content(corps).exchange()).hasStatus(200);
	}

	@Test
	void sansJeton_401() throws Exception {
		var r = mvc.get().uri("/api/facultes").with(anonymous()).exchange();
		assertThat(r).hasStatus(401);
		assertThat(lire(r, "$.code")).isEqualTo("NON_AUTHENTIFIE");
		assertThat(mvc.get().uri("/actuator/health").with(anonymous()).exchange()).hasStatus(200);
		assertThat(mvc.get().uri("/actuator/env").with(Jetons.etudiant(null)).exchange()).hasStatus(403);
	}

	private MvcTestResult creerDepartement(RequestPostProcessor utilisateur, String faculte) {
		return mvc.post().uri("/api/departements").with(utilisateur).contentType(MediaType.APPLICATION_JSON)
				.content("{\"faculteId\":\"%s\",\"code\":\"D1\",\"nom\":\"Dép\"}".formatted(faculte)).exchange();
	}

	private String creerFaculte() throws Exception {
		return lire(post("/api/facultes", faculte(code())), "$.id");
	}

	private String creerModule(String faculte) throws Exception {
		String dep = lire(post("/api/departements",
				"{\"faculteId\":\"%s\",\"code\":\"INFO\",\"nom\":\"Informatique\"}".formatted(faculte)), "$.id");
		String fil = lire(post("/api/filieres",
				"{\"departementId\":\"%s\",\"code\":\"MIA\",\"intitule\":\"Master IA\",\"niveau\":\"Master\"}"
						.formatted(dep)), "$.id");
		String sem = lire(post("/api/semestres",
				"{\"filiereId\":\"%s\",\"numero\":3,\"intitule\":\"Semestre 3\"}".formatted(fil)), "$.id");
		return lire(post("/api/modules", """
				{"semestreId":"%s","code":"DL-S3","intitule":"Deep Learning","credits":6,
				 "volumeCours":24,"volumeTD":12,"volumeTP":12}""".formatted(sem)), "$.id");
	}

	private static String code() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

	private static String faculte(String code) {
		return "{\"code\":\"%s\",\"nom\":\"Faculté des Sciences\",\"ville\":\"Rabat\"}".formatted(code);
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

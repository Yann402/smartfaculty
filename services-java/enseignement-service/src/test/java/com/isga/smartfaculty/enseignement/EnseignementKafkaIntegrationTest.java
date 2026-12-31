package com.isga.smartfaculty.enseignement;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/** V2 : mêmes contrats REST que la V1, mais validation sur les projections alimentées par Kafka. */
@TestPropertySource(properties = "smartfaculty.kafka.duree-tentatives-ms=1000")
class EnseignementKafkaIntegrationTest extends BaseKafkaTest {

	private static final String FACULTE = UUID.randomUUID().toString();

	@Autowired
	private KafkaTemplate<String, String> kafka;

	@Autowired
	private JdbcClient jdbc;

	private String module;
	private String prof;

	@BeforeEach
	void preparer() {
		module = UUID.randomUUID().toString();
		prof = UUID.randomUUID().toString();
	}

	@Test
	void memeContratQuEnV1_201_409_404() throws Exception {
		publierLesDeux();
		var cree = creer();
		assertThat(cree).hasStatus(201);
		assertThat(lire(cree, "$.faculteId")).isEqualTo(FACULTE);
		assertThat(lire(creer(), "$.code")).isEqualTo("DOUBLON");
		prof = UUID.randomUUID().toString();
		assertThat(lire(creer(), "$.code")).isEqualTo("PROFESSEUR_INTROUVABLE");

		var evenement = lire("enseignement.events", lire(cree, "$.id"), 1).get(0);
		verifierContrat("enseignement.schema.json", evenement.value());
	}

	@Test
	void evenementDuplique_unSeulEffet() {
		String message = evtModule(UUID.randomUUID(), 0, "ACTIF");
		envoyer("module.events", module, message);
		envoyer("module.events", module, message);
		envoyer("module.events", module, evtModule(UUID.randomUUID(), 1, "ACTIF"));
		attendre(() -> versionModule() == 1);
		assertThat(jdbc.sql("select count(*) from projection_module where module_id = ?").param(UUID.fromString(module))
				.query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void evenementsDansLeDesordre_laVersionLaPlusRecenteGagne() {
		envoyer("module.events", module, evtModule(UUID.randomUUID(), 5, "ARCHIVE"));
		envoyer("module.events", module, evtModule(UUID.randomUUID(), 3, "ACTIF"));
		UUID dernier = UUID.randomUUID();
		envoyer("module.events", module, evtModule(dernier, 4, "ACTIF"));
		attendre(() -> jdbc.sql("select count(*) from evenement_traite where event_id = ?").param(dernier)
				.query(Long.class).single() == 1);
		assertThat(versionModule()).isEqualTo(5);
		assertThat(jdbc.sql("select statut from projection_module where module_id = ?").param(UUID.fromString(module))
				.query(String.class).single()).isEqualTo("ARCHIVE");
	}

	@Test
	void desactivationTardive_affectationAReexaminer_puisRevalidable() throws Exception {
		publierLesDeux();
		String id = lire(creer(), "$.id");
		envoyer("professeur.events", prof, evtProf(1, "INACTIF"));
		attendre(() -> "A_REEXAMINER".equals(champ(id, "$.statut")));
		assertThat(champ(id, "$.motifReexamen")).isEqualTo("PROFESSEUR_INACTIF");
		assertThat(lire("enseignement.events", id, 2)).extracting(m -> JsonPath.<String>read(m.value(), "$.payload.statut"))
				.containsExactly("ACTIVE", "A_REEXAMINER");

		envoyer("professeur.events", prof, evtProf(2, "ACTIF"));
		attendre(() -> mvc.put().uri("/api/enseignements/" + id).contentType(MediaType.APPLICATION_JSON).content(corps())
				.exchange().getResponse().getStatus() == 200);
		assertThat(champ(id, "$.statut")).isEqualTo("ACTIVE");
	}

	@Test
	void messageIllisible_partAuDlt_sansBloquerLaSuite_puisRejeuPossible() throws Exception {
		String cle = UUID.randomUUID().toString();
		envoyer("module.events", cle, "{ceci n'est pas du JSON");
		envoyer("module.events", module, evtModule(UUID.randomUUID(), 0, "ACTIF"));
		attendre(() -> versionModule() == 0);
		assertThat(lire("module.events.enseignement.dlt", cle, 1)).hasSize(1);
		assertThat(Integer.parseInt(etat("$[0].enEchec"))).isPositive();

		var rejeu = mvc.post().uri("/api/enseignements/projections/rejeu-echecs").exchange();
		assertThat(rejeu).hasStatus(200);
		assertThat(Integer.parseInt(lire(rejeu, "$.restants"))).isPositive(); // toujours illisible : il reste au DLT
	}

	@Test
	void reconstruction_retrouveLesMemesProjections() throws Exception {
		publierLesDeux();
		long avant = Long.parseLong(etat("$[0].elements"));
		assertThat(mvc.post().uri("/api/enseignements/projections/reconstruction").exchange()).hasStatus(202);
		attendre(() -> Long.parseLong(etat("$[0].elements")) >= avant && "0".equals(etat("$[0].retard"))
				&& "0".equals(etat("$[1].retard")));
		assertThat(creer()).hasStatus(201);
	}

	@Test
	void projectionNonPrete_503_plutotQuUnFaux404() throws Exception {
		publierLesDeux();
		attendre(() -> "0".equals(etat("$[0].retard")) && "0".equals(etat("$[1].retard")));
		// Projection vide : le service ne peut pas affirmer que le module n'existe pas
		jdbc.sql("create table projection_module_copie as select * from projection_module").update();
		jdbc.sql("truncate projection_module").update();
		var r = creer();
		jdbc.sql("insert into projection_module select * from projection_module_copie").update();
		jdbc.sql("drop table projection_module_copie").update();
		assertThat(r).hasStatus(503);
		assertThat(lire(r, "$.code")).isEqualTo("PROJECTION_NON_PRETE");
	}

	@Test
	void exploitation_reserveeALAdministrateurGlobal() {
		assertThat(mvc.get().uri("/api/enseignements/projections").with(Jetons.adminFaculte(FACULTE)).exchange())
				.hasStatus(403);
	}

	private void publierLesDeux() {
		envoyer("module.events", module, evtModule(UUID.randomUUID(), 0, "ACTIF"));
		envoyer("professeur.events", prof, evtProf(0, "ACTIF"));
		attendre(() -> versionModule() == 0 && jdbc.sql("select count(*) from projection_professeur where professeur_id = ?")
				.param(UUID.fromString(prof)).query(Long.class).single() == 1);
	}

	private long versionModule() {
		return jdbc.sql("select version from projection_module where module_id = ?").param(UUID.fromString(module))
				.query(Long.class).optional().orElse(-1L);
	}

	private void envoyer(String topic, String cle, String message) {
		kafka.send(topic, cle, message).join();
	}

	private String evtModule(UUID eventId, int version, String statut) {
		return """
				{"eventId":"%s","eventType":"ModuleUpdated","schemaVersion":1,"aggregateId":"%s","aggregateVersion":%d,
				 "occurredAt":"%s","correlationId":"test","payload":{"code":"DL","intitule":"Deep Learning",
				 "semestreId":"%s","filiereId":"%s","faculteId":"%s","statut":"%s","champFutur":"ignoré"}}"""
				.formatted(eventId, module, version, Instant.now(), UUID.randomUUID(), UUID.randomUUID(), FACULTE, statut);
	}

	private String evtProf(int version, String statut) {
		return """
				{"eventId":"%s","eventType":"ProfesseurUpdated","schemaVersion":1,"aggregateId":"%s","aggregateVersion":%d,
				 "occurredAt":"%s","correlationId":"test","payload":{"nomAffiche":"Sara Alaoui","statut":"%s",
				 "affiliations":[{"faculteId":"%s","dateDebut":"2020-09-01","dateFin":null}]}}"""
				.formatted(UUID.randomUUID(), prof, version, Instant.now(), statut, FACULTE);
	}

	private MvcTestResult creer() {
		return mvc.post().uri("/api/enseignements").contentType(MediaType.APPLICATION_JSON).content(corps()).exchange();
	}

	private String corps() {
		return """
				{"moduleId":"%s","professeurId":"%s","anneeUniversitaire":"2026-2027","type":"COURS","groupe":null,
				 "volumeHoraire":24}""".formatted(module, prof);
	}

	private String champ(String id, String chemin) {
		return lire(mvc.get().uri("/api/enseignements/" + id).exchange(), chemin);
	}

	private String etat(String chemin) {
		return lire(mvc.get().uri("/api/enseignements/projections").exchange(), chemin);
	}

	private static String lire(MvcTestResult r, String chemin) {
		try {
			return String.valueOf((Object) JsonPath.read(r.getResponse().getContentAsString(), chemin));
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void attendre(BooleanSupplier condition) {
		long fin = System.nanoTime() + Duration.ofSeconds(25).toNanos();
		while (!condition.getAsBoolean()) {
			assertThat(System.nanoTime()).as("délai dépassé").isLessThan(fin);
			try {
				Thread.sleep(100);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}
}

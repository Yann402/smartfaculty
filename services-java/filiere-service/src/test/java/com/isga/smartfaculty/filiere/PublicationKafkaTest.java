package com.isga.smartfaculty.filiere;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

class PublicationKafkaTest extends BaseKafkaTest {

	@Autowired
	private JdbcClient jdbc;

	@Test
	void cycleDeVieDUnModule_publieDansLOrdreEtConformeAuContrat() throws Exception {
		String semestre = semestre();
		String id = lire(creerModule(semestre, "DL"), "$.id");
		mvc.put().uri("/api/modules/" + id).contentType(MediaType.APPLICATION_JSON).content("""
				{"code":"DL","intitule":"Deep Learning avancé","credits":6,"volumeCours":24,"volumeTD":12,"volumeTP":12}""")
				.exchange();
		mvc.patch().uri("/api/modules/" + id + "/statut").contentType(MediaType.APPLICATION_JSON)
				.content("{\"statut\":\"ARCHIVE\"}").exchange();

		var messages = lire("module.events", id, 3);
		assertThat(messages).extracting(m -> JsonPath.<String>read(m.value(), "$.eventType"))
				.containsExactly("ModuleCreated", "ModuleUpdated", "ModuleArchived");
		assertThat(messages).extracting(m -> JsonPath.<Integer>read(m.value(), "$.aggregateVersion")).containsExactly(0, 1, 2);
		assertThat(messages).extracting(m -> m.partition()).containsOnly(messages.get(0).partition());
		for (var m : messages) {
			verifierContrat("module.schema.json", m.value());
		}
	}

	@Test
	void creationRefusee_aucunEvenement() throws Exception {
		String semestre = semestre();
		assertThat(creerModule(semestre, "ML")).hasStatus(201);
		assertThat(creerModule(semestre, "ML")).hasStatus(409);
		assertThat(jdbc.sql("select count(*) from outbox where contenu like ?").param("%" + semestre + "%")
				.query(Long.class).single()).isEqualTo(1);
	}

	private MvcTestResult creerModule(String semestre, String code) {
		return post("/api/modules", """
				{"semestreId":"%s","code":"%s","intitule":"Module","credits":6,"volumeCours":24,"volumeTD":12,"volumeTP":12}"""
				.formatted(semestre, code));
	}

	private String semestre() throws Exception {
		String fac = lire(post("/api/facultes", "{\"code\":\"%s\",\"nom\":\"F\",\"ville\":\"Rabat\"}"
				.formatted(UUID.randomUUID().toString().substring(0, 8))), "$.id");
		String dep = lire(post("/api/departements", "{\"faculteId\":\"%s\",\"code\":\"D\",\"nom\":\"D\"}".formatted(fac)), "$.id");
		String fil = lire(post("/api/filieres",
				"{\"departementId\":\"%s\",\"code\":\"F\",\"intitule\":\"F\",\"niveau\":\"Master\"}".formatted(dep)), "$.id");
		return lire(post("/api/semestres", "{\"filiereId\":\"%s\",\"numero\":1,\"intitule\":\"S1\"}".formatted(fil)), "$.id");
	}

	private MvcTestResult post(String url, String json) {
		return mvc.post().uri(url).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String lire(MvcTestResult r, String chemin) throws Exception {
		return JsonPath.read(r.getResponse().getContentAsString(), chemin).toString();
	}
}

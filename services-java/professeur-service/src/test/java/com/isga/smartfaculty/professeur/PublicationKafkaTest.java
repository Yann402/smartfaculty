package com.isga.smartfaculty.professeur;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

class PublicationKafkaTest extends BaseKafkaTest {

	@Test
	void creationAffiliationDesactivation_publieesSansDonneeInutile() throws Exception {
		String u = UUID.randomUUID().toString().substring(0, 12);
		String grade = lire(post("/api/grades", "{\"code\":\"%s\",\"libelle\":\"G\"}".formatted(u)), "$.id");
		String id = lire(post("/api/professeurs", """
				{"matricule":"%s","nom":"Alaoui","prenom":"Sara","emailProfessionnel":"%s@smartfaculty.local","gradeId":"%s"}"""
				.formatted(u, u, grade)), "$.id");
		post("/api/professeurs/" + id + "/affiliations",
				"{\"faculteId\":\"%s\",\"dateDebut\":\"2024-09-01\"}".formatted(UUID.randomUUID()));
		mvc.patch().uri("/api/professeurs/" + id + "/statut").contentType(MediaType.APPLICATION_JSON)
				.content("{\"statut\":\"INACTIF\"}").exchange();

		var messages = lire("professeur.events", id, 3);
		assertThat(messages).extracting(m -> JsonPath.<String>read(m.value(), "$.eventType"))
				.containsExactly("ProfesseurCreated", "ProfesseurUpdated", "ProfesseurDeactivated");
		for (var m : messages) {
			verifierContrat("professeur.schema.json", m.value());
			assertThat(m.value()).doesNotContain("smartfaculty.local");
		}
	}

	private MvcTestResult post(String url, String json) {
		return mvc.post().uri(url).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String lire(MvcTestResult r, String chemin) throws Exception {
		return JsonPath.read(r.getResponse().getContentAsString(), chemin).toString();
	}
}

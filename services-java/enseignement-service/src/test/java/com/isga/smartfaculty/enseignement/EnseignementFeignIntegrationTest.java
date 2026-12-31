package com.isga.smartfaculty.enseignement;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.isga.smartfaculty.enseignement.depot.EnseignementRepository;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/** V1 de bout en bout : vrai client Feign, vrai HTTP, vrai PostgreSQL ; seuls les deux services distants sont simulés. */
class EnseignementFeignIntegrationTest extends BaseIntegrationTest {

	private static final String FACULTE = UUID.randomUUID().toString();
	private static final HttpServer DISTANT = demarrer();
	private static volatile int statutProf;
	private static volatile long delaiProfMs;
	private static volatile String correlationRecue;
	private static volatile String jetonRecu;
	private static final AtomicInteger appelsProf = new AtomicInteger();

	@Autowired
	private EnseignementRepository depot;

	@Autowired
	private CircuitBreakerRegistry circuits;

	private String module;
	private String prof;

	@DynamicPropertySource
	static void adresses(DynamicPropertyRegistry r) {
		String url = "http://localhost:" + DISTANT.getAddress().getPort();
		r.add("spring.cloud.discovery.client.simple.instances.professeur-service[0].uri", () -> url);
		r.add("spring.cloud.discovery.client.simple.instances.filiere-service[0].uri", () -> url);
		r.add("spring.cloud.openfeign.client.config.default.connect-timeout", () -> 1000);
		r.add("spring.cloud.openfeign.client.config.default.read-timeout", () -> 2000);
	}

	@BeforeEach
	void preparer() {
		statutProf = 200;
		delaiProfMs = 0;
		module = UUID.randomUUID().toString();
		prof = UUID.randomUUID().toString();
		depot.deleteAll();
		appelsProf.set(0);
		circuits.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
	}

	@AfterAll
	static void arreter() {
		DISTANT.stop(0);
	}

	@Test
	void creationNominale_201_etCorrelationTransmise() throws Exception {
		var r = mvc.post().uri("/api/enseignements").header("X-Correlation-Id", "req-1042")
				.contentType(MediaType.APPLICATION_JSON).content(corps("COURS", null, 24)).exchange();
		assertThat(r).hasStatus(201);
		assertThat(lire(r, "$.faculteId")).isEqualTo(FACULTE);
		assertThat(correlationRecue).isEqualTo("req-1042");
		assertThat(jetonRecu).startsWith("Bearer ");
	}

	@Test
	void doublon_409_puisPossibleApresAnnulation() throws Exception {
		String id = lire(creer("COURS", null, 24), "$.id");
		assertThat(lire(creer("COURS", null, 10), "$.code")).isEqualTo("DOUBLON");
		assertThat(creer("COURS", "G1", 10)).hasStatus(201);
		assertThat(mvc.patch().uri("/api/enseignements/" + id + "/annulation").exchange()).hasStatus(200);
		assertThat(creer("COURS", null, 24)).hasStatus(201);
	}

	@Test
	void professeurInexistant_404() throws Exception {
		statutProf = 404;
		assertThat(creer("COURS", null, 24)).hasStatus(404);
		assertThat(depot.count()).isZero();
	}

	@Test
	void serviceProfesseurEnErreur_503_etRienNEstCree() throws Exception {
		statutProf = 500;
		assertThat(creer("COURS", null, 24)).hasStatus(503);
		assertThat(depot.count()).isZero();
	}

	@Test
	void serviceProfesseurTropLent_503_dansUnDelaiBorne() throws Exception {
		delaiProfMs = 6000;
		long debut = System.nanoTime();
		assertThat(creer("COURS", null, 24)).hasStatus(503);
		assertThat((System.nanoTime() - debut) / 1_000_000).isLessThan(5000);
		assertThat(depot.count()).isZero();
	}

	@Test
	void entreesInvalides_400() throws Exception {
		assertThat(creer("COURS", null, 0)).hasStatus(400);
		assertThat(creer("SEMINAIRE", null, 10)).hasStatus(400);
	}

	@Test
	void chargeHoraire_distingueLesTypes_etIgnoreLesAnnulees() throws Exception {
		creer("COURS", null, 24);
		creer("TD", "G1", 10);
		creer("TD", "G2", 12);
		String annulee = lire(creer("TP", null, 30), "$.id");
		mvc.patch().uri("/api/enseignements/" + annulee + "/annulation").exchange();

		var r = mvc.get().uri("/api/enseignements/charges?professeurId=" + prof + "&annee=2026-2027").exchange();
		assertThat(lire(r, "$.cours")).isEqualTo("24");
		assertThat(lire(r, "$.td")).isEqualTo("22");
		assertThat(lire(r, "$.tp")).isEqualTo("0");
		assertThat(lire(r, "$.total")).isEqualTo("46");
	}

	@Test
	void circuit_souvreApresLesEchecs_bloquePuisSeReferme() throws Exception {
		statutProf = 500;
		for (int i = 0; i < 4; i++) {
			assertThat(lire(creer("COURS", null, 24), "$.code")).isEqualTo("SERVICE_INDISPONIBLE");
		}
		int avant = appelsProf.get();
		assertThat(lire(creer("COURS", null, 24), "$.code")).isEqualTo("CIRCUIT_OUVERT");
		assertThat(appelsProf.get()).isEqualTo(avant); // l'appel n'est même pas parti

		statutProf = 200;
		Thread.sleep(1100); // délai d'ouverture écoulé : demi-ouverture
		assertThat(creer("COURS", null, 24)).hasStatus(201);
		assertThat(circuits.circuitBreaker("professeur-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
	}

	@Test
	void desIntrouvables_nOuvrentPasLeCircuit() throws Exception {
		statutProf = 404;
		for (int i = 0; i < 6; i++) {
			assertThat(creer("COURS", null, 24)).hasStatus(404);
		}
		assertThat(circuits.circuitBreaker("professeur-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
	}

	@Test
	void droits_selonRoleEtPerimetre() throws Exception {
		String filiere = "30000000-0000-4000-8000-000000000001";
		String ailleurs = UUID.randomUUID().toString();
		assertThat(creerAvec(Jetons.adminFaculte(ailleurs))).isEqualTo(403);
		assertThat(creerAvec(Jetons.coordinateur(FACULTE, ailleurs))).isEqualTo(403);
		assertThat(creerAvec(Jetons.enseignant(FACULTE, prof))).isEqualTo(403);
		assertThat(depot.count()).isZero();
		assertThat(creerAvec(Jetons.coordinateur(FACULTE, filiere))).isEqualTo(201);

		assertThat(visibles(Jetons.enseignant(FACULTE, prof))).isEqualTo("1");
		assertThat(visibles(Jetons.enseignant(FACULTE, ailleurs))).isEqualTo("0");
		assertThat(visibles(Jetons.adminFaculte(ailleurs))).isEqualTo("0");
		assertThat(mvc.get().uri("/api/enseignements").with(Jetons.etudiant(filiere)).exchange()).hasStatus(403);
	}

	private int creerAvec(RequestPostProcessor utilisateur) {
		return mvc.post().uri("/api/enseignements").with(utilisateur).contentType(MediaType.APPLICATION_JSON)
				.content(corps("COURS", null, 24)).exchange().getResponse().getStatus();
	}

	private String visibles(RequestPostProcessor utilisateur) throws Exception {
		return lire(mvc.get().uri("/api/enseignements").with(utilisateur).exchange(), "$.totalElements");
	}

	private MvcTestResult creer(String type, String groupe, int volume) {
		return mvc.post().uri("/api/enseignements").contentType(MediaType.APPLICATION_JSON)
				.content(corps(type, groupe, volume)).exchange();
	}

	private String corps(String type, String groupe, int volume) {
		return """
				{"moduleId":"%s","professeurId":"%s","anneeUniversitaire":"2026-2027","type":"%s","groupe":%s,
				 "volumeHoraire":%d}""".formatted(module, prof, type, groupe == null ? "null" : "\"" + groupe + "\"", volume);
	}

	private static String lire(MvcTestResult r, String chemin) throws Exception {
		return JsonPath.read(r.getResponse().getContentAsString(), chemin).toString();
	}

	private static HttpServer demarrer() {
		try {
			HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			s.setExecutor(Executors.newCachedThreadPool(tache -> {
				Thread t = new Thread(tache);
				t.setDaemon(true);
				return t;
			}));
			s.createContext("/api/professeurs/", ex -> {
				appelsProf.incrementAndGet();
				jetonRecu = ex.getRequestHeaders().getFirst("Authorization");
				correlationRecue = ex.getRequestHeaders().getFirst("X-Correlation-Id");
				try {
					Thread.sleep(delaiProfMs);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				repondre(ex, statutProf, """
						{"id":"%s","statut":"ACTIF","nom":"ignoré",
						 "affiliations":[{"faculteId":"%s","dateDebut":"2020-09-01","dateFin":null}]}""");
			});
			s.createContext("/api/modules/", ex -> repondre(ex, 200, """
					{"id":"%s","statut":"ACTIF","semestreId":"40000000-0000-4000-8000-000000000001",
					 "filiereId":"30000000-0000-4000-8000-000000000001","faculteId":"%s"}"""));
			s.start();
			return s;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void repondre(com.sun.net.httpserver.HttpExchange ex, int statut, String modele) throws IOException {
		String chemin = ex.getRequestURI().getPath();
		byte[] json = modele.formatted(chemin.substring(chemin.lastIndexOf('/') + 1), FACULTE)
				.getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders(statut, json.length);
		ex.getResponseBody().write(json);
		ex.close();
	}
}

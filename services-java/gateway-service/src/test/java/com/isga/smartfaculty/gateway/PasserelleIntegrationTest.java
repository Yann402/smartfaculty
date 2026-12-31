package com.isga.smartfaculty.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.sun.net.httpserver.HttpServer;

@SpringBootTest
@AutoConfigureMockMvc
class PasserelleIntegrationTest {

	private static volatile String correlation;

	@DynamicPropertySource
	static void services(DynamicPropertyRegistry r) throws Exception {
		HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		s.createContext("/api/facultes", ex -> {
			correlation = ex.getRequestHeaders().getFirst("X-Correlation-Id");
			byte[] json = "{\"source\":\"filiere\"}".getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.getResponseHeaders().add("X-Correlation-Id", correlation);
			ex.sendResponseHeaders(200, json.length);
			ex.getResponseBody().write(json);
			ex.close();
		});
		s.start();
		r.add("spring.cloud.discovery.client.simple.instances.filiere-service[0].uri",
				() -> "http://localhost:" + s.getAddress().getPort());
	}

	@Autowired
	private MockMvcTester mvc;

	@Test
	void route_etTransmetUnSeulCorrelationId() throws Exception {
		var r = mvc.get().uri("/api/facultes").with(utilisateur("a")).exchange();
		assertThat(r).hasStatus(200);
		assertThat(r.getResponse().getContentAsString()).contains("filiere");
		assertThat(correlation).isNotBlank();
		assertThat(r.getResponse().getHeaders("X-Correlation-Id")).containsExactly(correlation);
	}

	@Test
	void sansJeton_401AuFormatProblemDetails() throws Exception {
		var r = mvc.get().uri("/api/facultes").exchange();
		assertThat(r).hasStatus(401);
		assertThat(r.getResponse().getContentAsString()).contains("NON_AUTHENTIFIE");
	}

	@Test
	void serviceAbsent_503Explicite() throws Exception {
		// MockMvc n'exécute pas le "forward" lui-même : on vérifie qu'il est demandé, puis ce qu'il renvoie
		assertThat(mvc.get().uri("/api/professeurs").with(utilisateur("b")).exchange().getResponse().getForwardedUrl())
				.isEqualTo("/indisponible");
		var r = mvc.get().uri("/indisponible").with(utilisateur("b")).exchange();
		assertThat(r).hasStatus(503);
		assertThat(r.getResponse().getContentAsString()).contains("SERVICE_INDISPONIBLE");
	}

	@Test
	void tropDeRequetes_429_parUtilisateur() {
		RequestPostProcessor pressee = utilisateur(UUID.randomUUID().toString());
		boolean limitee = false;
		for (int i = 0; i < 12 && !limitee; i++) { // 12 : couvre un changement de minute pendant le test
			limitee = mvc.get().uri("/api/facultes").with(pressee).exchange().getResponse().getStatus() == 429;
		}
		assertThat(limitee).isTrue();
		assertThat(mvc.get().uri("/api/facultes").with(utilisateur(UUID.randomUUID().toString())).exchange()).hasStatus(200);
	}

	@Test
	void cors_seulesLesOriginesPrevues() {
		assertThat(preflight("http://localhost:3000")).isEqualTo("http://localhost:3000");
		assertThat(preflight("http://pirate.example")).isNull();
	}

	@Test
	void supervision_reserveeALAdministrateurGlobal() {
		assertThat(mvc.get().uri("/supervision/circuits").with(utilisateur("c")).exchange()).hasStatus(403);
	}

	private String preflight(String origine) {
		return mvc.options().uri("/api/facultes").header("Origin", origine)
				.header("Access-Control-Request-Method", "GET").exchange().getResponse()
				.getHeader("Access-Control-Allow-Origin");
	}

	private static RequestPostProcessor utilisateur(String nom) {
		return jwt().jwt(j -> j.subject(nom));
	}
}

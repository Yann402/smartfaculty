package com.isga.smartfaculty.filiere;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

/** Vrais jetons signés RS256, vérifiés avec les clés publiques publiées par un faux security-service. */
class ValidationJwtTest extends BaseIntegrationTest {

	private static final String ISSUER = "http://localhost:9000";
	private static final RSAKey CLE = generer();
	private static final RSAKey CLE_PIRATE = generer();

	@DynamicPropertySource
	static void cles(DynamicPropertyRegistry r) throws Exception {
		HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		byte[] jwks = new JWKSet(CLE.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
		s.createContext("/jwks", ex -> {
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(200, jwks.length);
			ex.getResponseBody().write(jwks);
			ex.close();
		});
		s.start();
		r.add("OIDC_JWKS_URI", () -> "http://localhost:" + s.getAddress().getPort() + "/jwks");
	}

	@Test
	void jetonValide_accepte() throws Exception {
		assertThat(appeler(CLE, ISSUER, "smartfaculty-api", 300)).isEqualTo(200);
	}

	@Test
	void signatureInconnue_refusee() throws Exception {
		assertThat(appeler(CLE_PIRATE, ISSUER, "smartfaculty-api", 300)).isEqualTo(401);
	}

	@Test
	void jetonExpire_refuse() throws Exception {
		assertThat(appeler(CLE, ISSUER, "smartfaculty-api", -300)).isEqualTo(401);
	}

	@Test
	void mauvaisIssuer_refuse() throws Exception {
		assertThat(appeler(CLE, "http://ailleurs", "smartfaculty-api", 300)).isEqualTo(401);
	}

	@Test
	void mauvaiseAudience_refusee() throws Exception {
		assertThat(appeler(CLE, ISSUER, "autre-api", 300)).isEqualTo(401);
	}

	private int appeler(RSAKey cle, String issuer, String audience, int dureeSecondes) throws Exception {
		SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(CLE.getKeyID()).build(),
				new JWTClaimsSet.Builder().subject("test").issuer(issuer).audience(audience)
						.expirationTime(Date.from(Instant.now().plusSeconds(dureeSecondes)))
						.claim("roles", List.of("ADMIN_GLOBAL")).build());
		jwt.sign(new RSASSASigner(cle));
		return mvc.get().uri("/api/facultes").with(anonymous()).header("Authorization", "Bearer " + jwt.serialize())
				.exchange().getResponse().getStatus();
	}

	private static RSAKey generer() {
		try {
			return new RSAKeyGenerator(2048).keyID("cle-test").generate();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}

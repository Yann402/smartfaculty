package com.isga.smartfaculty.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;

/** Vrai parcours OIDC : page de connexion, Authorization Code + PKCE, jeton signé, puis appel de l'API. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

	private static final String RETOUR = "http://localhost:3000/connexion/retour";
	private static final String VERIFICATEUR = "verificateur-pkce-de-test-suffisamment-long-0123456789";
	private static final String FST = "10000000-0000-4000-8000-000000000001";
	private static final String FEG = "10000000-0000-4000-8000-000000000002";

	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	static {
		POSTGRES.start();
	}

	@TempDir
	static Path dossier;

	@DynamicPropertySource
	static void cle(DynamicPropertyRegistry r) {
		r.add("CLE_JWT", () -> dossier.resolve("jwt.json").toString());
	}

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void jeton_contientRolePerimetreEtAudience() throws Exception {
		var claims = SignedJWT.parse(jeton("prof.alaoui")).getJWTClaimsSet();
		assertThat(claims.getStringListClaim("roles")).containsExactly("ENSEIGNANT");
		assertThat(claims.getStringListClaim("facultes")).containsExactly(FST);
		assertThat(claims.getStringClaim("professeur_id")).isEqualTo("80000000-0000-4000-8000-000000000001");
		assertThat(claims.getAudience()).containsExactly("smartfaculty-api");
		assertThat(claims.getIssuer()).isEqualTo("http://localhost:9000");
	}

	@Test
	void sansPkce_refuse() throws Exception {
		var r = mvc.get().uri("/oauth2/authorize?response_type=code&client_id=smartfaculty-web&scope=openid&redirect_uri="
				+ RETOUR).session(connecter("admin", "mot-de-passe-test")).exchange();
		assertThat(r.getResponse().getRedirectedUrl()).contains("error=invalid_request");
	}

	/** Renouvellement silencieux du frontend : la réponse revient à l'application, jamais à une adresse inconnue. */
	@Test
	void sansSession_promptNone_repondLoginRequired() throws Exception {
		String demande = "/oauth2/authorize?response_type=code&client_id=smartfaculty-web&scope=openid&prompt=none&state=a%26b"
				+ "&code_challenge=x&code_challenge_method=S256&redirect_uri=";
		var r = mvc.get().uri(URI.create(demande + "http://localhost:3000/connexion/silencieuse"))
				.accept(MediaType.TEXT_HTML).exchange();
		assertThat(r.getResponse().getRedirectedUrl())
				.isEqualTo("http://localhost:3000/connexion/silencieuse?error=login_required&state=a%26b");
		var inconnue = mvc.get().uri(URI.create(demande + "https://pirate.example/")).accept(MediaType.TEXT_HTML).exchange();
		assertThat(inconnue).hasStatus(400);
		assertThat(inconnue.getResponse().getRedirectedUrl()).isNull();
	}

	/** Un second en-tête CORS, en plus de celui de la passerelle, ferait refuser la réponse par le navigateur. */
	@Test
	void cors_reserveAuProtocoleOidc() {
		String origine = "http://localhost:3000";
		assertThat(mvc.get().uri("/.well-known/openid-configuration").header("Origin", origine).exchange())
				.headers().hasValue("Access-Control-Allow-Origin", origine);
		assertThat(mvc.get().uri("/api/comptes/moi").header("Origin", origine).exchange())
				.headers().doesNotContainHeader("Access-Control-Allow-Origin");
	}

	@Test
	void pageDeConnexion_enFrancaisEtSansDetailSurLErreur() {
		assertThat(mvc.get().uri("/login").param("error", "").exchange()).hasStatus(200).bodyText()
				.contains("lang=\"fr\"", "_csrf", "Nom d'utilisateur ou mot de passe incorrect.");
		assertThat(mvc.get().uri("/connexion/page.css").exchange()).hasStatus(200);
	}

	@Test
	void mauvaisVerificateur_refuse() throws Exception {
		String code = code(connecter("admin", "mot-de-passe-test"));
		assertThat(echanger(code, "un-autre-verificateur-0123456789-0123456789-0123")).hasStatus(400);
	}

	@Test
	void mauvaisMotDePasse_refuseEtJournalise() {
		var r = mvc.post().uri("/login").with(csrf()).param("username", "admin").param("password", "faux").exchange();
		assertThat(r.getResponse().getRedirectedUrl()).endsWith("/login?error");
		assertThat(jdbc.sql("select count(*) from journal_securite where action = 'ECHEC_CONNEXION' and acteur = 'admin'")
				.query(Long.class).single()).isPositive();
	}

	@Test
	void compteDesactive_nObtientPlusDeJeton_memeAvecUneSessionOuverte() throws Exception {
		String admin = jeton("admin");
		String nom = "temp." + UUID.randomUUID().toString().substring(0, 8);
		var cree = creer(admin, nom, "ETUDIANT", FST);
		assertThat(cree).hasStatus(201);
		String id = JsonPath.read(cree.getResponse().getContentAsString(), "$.id");
		assertThat(cree.getResponse().getContentAsString()).doesNotContain("motDePasse").doesNotContain("bcrypt");

		MockHttpSession session = connecter(nom, "un-mot-de-passe");
		assertThat(code(session)).isNotNull();
		assertThat(mvc.patch().uri("/api/comptes/" + id + "/statut").header("Authorization", "Bearer " + admin)
				.contentType(MediaType.APPLICATION_JSON).content("{\"actif\":false}").exchange()).hasStatus(200);

		String code = code(session);
		assertThat(echanger(code, VERIFICATEUR).getResponse().getStatus()).isNotEqualTo(200);
	}

	@Test
	void delegation_adminFaculteLimiteASonPerimetreEtASesRoles() throws Exception {
		String fst = jeton("admin.fst");
		assertThat(creer(fst, "ok." + suffixe(), "ENSEIGNANT", FST)).hasStatus(201);
		assertThat(creer(fst, "ko." + suffixe(), "ENSEIGNANT", FEG)).hasStatus(403);
		assertThat(creer(fst, "ko." + suffixe(), "ADMIN_GLOBAL", FST)).hasStatus(403);
		assertThat(creer(jeton("prof.alaoui"), "ko." + suffixe(), "ETUDIANT", FST)).hasStatus(403);
		assertThat(mvc.get().uri("/api/comptes").exchange()).hasStatus(401);
	}

	private static String suffixe() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

	private MvcTestResult creer(String jeton, String nom, String role, String faculte) {
		return mvc.post().uri("/api/comptes").header("Authorization", "Bearer " + jeton)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"nomUtilisateur":"%s","motDePasse":"un-mot-de-passe","nomAffiche":"Test","email":"%s@smartfaculty.local",
						 "roles":["%s"],"facultes":["%s"]}""".formatted(nom, nom, role, faculte)).exchange();
	}

	private String jeton(String utilisateur) throws Exception {
		var r = echanger(code(connecter(utilisateur, "mot-de-passe-test")), VERIFICATEUR);
		assertThat(r).hasStatus(200);
		return JsonPath.read(r.getResponse().getContentAsString(), "$.access_token");
	}

	private MockHttpSession connecter(String utilisateur, String motDePasse) {
		var r = mvc.post().uri("/login").with(csrf()).param("username", utilisateur).param("password", motDePasse).exchange();
		assertThat(r.getResponse().getRedirectedUrl()).doesNotContain("error");
		return (MockHttpSession) r.getRequest().getSession();
	}

	private String code(MockHttpSession session) throws Exception {
		String defi = Base64.getUrlEncoder().withoutPadding().encodeToString(
				MessageDigest.getInstance("SHA-256").digest(VERIFICATEUR.getBytes(StandardCharsets.US_ASCII)));
		var r = mvc.get().uri("/oauth2/authorize?response_type=code&client_id=smartfaculty-web&scope=openid&redirect_uri="
				+ RETOUR + "&code_challenge_method=S256&code_challenge=" + defi).session(session).exchange();
		for (String p : URI.create(r.getResponse().getRedirectedUrl()).getQuery().split("&")) {
			if (p.startsWith("code=")) {
				return URLDecoder.decode(p.substring(5), StandardCharsets.UTF_8);
			}
		}
		return null;
	}

	private MvcTestResult echanger(String code, String verificateur) {
		return mvc.post().uri("/oauth2/token").param("grant_type", "authorization_code").param("code", code)
				.param("redirect_uri", RETOUR).param("client_id", "smartfaculty-web").param("code_verifier", verificateur)
				.exchange();
	}
}

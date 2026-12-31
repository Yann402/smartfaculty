package com.isga.smartfaculty.security.oidc;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.isga.smartfaculty.security.compte.Compte;
import com.isga.smartfaculty.security.compte.CompteRepository;

import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/** Trois chaînes de filtres : le protocole OIDC, l'API des comptes (JWT), la page de connexion (session). */
@Configuration
public class OidcConfig {

	public static final String AUDIENCE = "smartfaculty-api";
	public static final String CLIENT_WEB = "smartfaculty-web";

	@Bean
	@Order(1)
	SecurityFilterChain protocole(HttpSecurity http, RegisteredClientRepository clients) throws Exception {
		http.oauth2AuthorizationServer(serveur -> {
			http.securityMatcher(serveur.getEndpointsMatcher());
			serveur.oidc(Customizer.withDefaults());
		});
		return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
				.cors(Customizer.withDefaults())
				.exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new ConnexionRequise(clients),
						new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
				.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain api(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver erreurs) throws Exception {
		return http.securityMatcher("/api/**", "/actuator/**", "/v3/api-docs/**")
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(a -> a
						.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
						.requestMatchers("/v3/api-docs/**").permitAll()
						.requestMatchers("/actuator/**").hasRole("ADMIN_GLOBAL")
						.anyRequest().authenticated())
				.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertisseur()))
						.authenticationEntryPoint((requete, reponse, ex) -> {
							reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
							erreurs.resolveException(requete, reponse, null, ex);
						}))
				.exceptionHandling(e -> e
						.accessDeniedHandler((requete, reponse, ex) -> erreurs.resolveException(requete, reponse, null, ex)))
				.build();
	}

	@Bean
	@Order(3)
	SecurityFilterChain connexion(HttpSecurity http) throws Exception {
		return http.authorizeHttpRequests(a -> a.requestMatchers("/error", "/connexion/**").permitAll().anyRequest().authenticated())
				.formLogin(f -> f.loginPage("/login").permitAll()).build();
	}

	/** Client public : le navigateur ne peut pas garder un secret, PKCE le remplace. */
	@Bean
	RegisteredClientRepository clients(@Value("${smartfaculty.origines-autorisees}") List<String> origines,
			@Value("${smartfaculty.passerelle}") String passerelle,
			@Value("${smartfaculty.jeton.duree-acces}") Duration duree) {
		RegisteredClient.Builder web = RegisteredClient.withId(UUID.randomUUID().toString()).clientId(CLIENT_WEB)
				.clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri(passerelle + "/swagger-ui/oauth2-redirect.html")
				.scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE)
				.clientSettings(ClientSettings.builder().requireProofKey(true).requireAuthorizationConsent(false).build())
				.tokenSettings(TokenSettings.builder().accessTokenTimeToLive(duree).build());
		for (String origine : origines) {
			web.redirectUri(origine + "/connexion/retour").redirectUri(origine + "/connexion/silencieuse")
					.postLogoutRedirectUri(origine + "/");
		}
		return new InMemoryRegisteredClientRepository(web.build());
	}

	/** Ajoute rôles et périmètre au jeton. Relus en base à chaque émission : un droit retiré disparaît en 15 min au plus. */
	@Bean
	OAuth2TokenCustomizer<JwtEncodingContext> contenuDesJetons(CompteClaims claims) {
		return contexte -> {
			if (AuthorizationGrantType.AUTHORIZATION_CODE.equals(contexte.getAuthorizationGrantType())) {
				Compte compte = claims.compteActif(contexte.getPrincipal().getName());
				contexte.getClaims().claim("name", compte.getNomAffiche())
						.claim("roles", compte.getRoles().stream().map(Enum::name).sorted().toList());
				if ("access_token".equals(contexte.getTokenType().getValue())) {
					contexte.getClaims().audience(List.of(AUDIENCE))
							.claim("uid", compte.getId().toString())
							.claim("facultes", textes(compte.getFacultes()))
							.claim("filieres", textes(compte.getFilieres()));
					if (compte.getProfesseurId() != null) {
						contexte.getClaims().claim("professeur_id", compte.getProfesseurId().toString());
					}
				}
			}
		};
	}

	private static List<String> textes(Collection<UUID> ids) {
		return ids.stream().map(UUID::toString).sorted().toList();
	}

	@Bean
	JWKSource<SecurityContext> cles(@Value("${smartfaculty.jeton.fichier-cle}") Path fichier) {
		return new ImmutableJWKSet<>(CleJwt.chargerOuCreer(fichier));
	}

	@Bean
	JwtDecoder verificateur(JWKSource<SecurityContext> cles, @Value("${smartfaculty.issuer}") String issuer) {
		NimbusJwtDecoder d = NimbusJwtDecoder.withJwkSource(cles).build();
		d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
				new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, a -> a != null && a.contains(AUDIENCE))));
		return d;
	}

	@Bean
	AuthorizationServerSettings parametres(@Value("${smartfaculty.issuer}") String issuer) {
		return AuthorizationServerSettings.builder().issuer(issuer).build();
	}

	@Bean
	PasswordEncoder encodeur() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // bcrypt
	}

	@Bean
	UserDetailsService utilisateurs(CompteRepository comptes) {
		return nom -> comptes.findByNomUtilisateur(nom)
				.map(c -> User.withUsername(c.getNomUtilisateur()).password(c.getMotDePasse()).disabled(!c.isActif())
						.authorities(List.of()).build())
				.orElseThrow(() -> new UsernameNotFoundException("Identifiants invalides"));
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${smartfaculty.origines-autorisees}") List<String> origines,
			@Value("${smartfaculty.passerelle}") String passerelle) {
		List<String> toutes = new ArrayList<>(origines);
		toutes.add(passerelle); // Swagger
		CorsConfiguration c = new CorsConfiguration();
		c.setAllowedOrigins(toutes);
		c.setAllowedMethods(List.of("GET", "POST"));
		c.setAllowedHeaders(List.of("*"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		// Seul le protocole OIDC est appelé directement ; pour /api, la passerelle répond déjà au contrôle CORS
		for (String chemin : List.of("/oauth2/**", "/.well-known/**", "/userinfo")) {
			source.registerCorsConfiguration(chemin, c);
		}
		return source;
	}

	private static JwtAuthenticationConverter convertisseur() {
		JwtAuthenticationConverter c = new JwtAuthenticationConverter();
		c.setJwtGrantedAuthoritiesConverter(jwt -> {
			List<String> roles = jwt.getClaimAsStringList("roles");
			return roles == null ? List.of()
					: roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
		});
		return c;
	}
}

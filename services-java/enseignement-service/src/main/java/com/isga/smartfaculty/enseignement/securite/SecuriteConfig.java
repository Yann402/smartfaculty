package com.isga.smartfaculty.enseignement.securite;

import java.util.Collection;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Chaque service vérifie lui-même le JWT (signature, expiration, issuer, audience), même derrière la passerelle.
 * Les droits fins (faculté, filière) sont contrôlés dans la couche service avec {@link Acces}.
 */
@Configuration
public class SecuriteConfig {

	@Bean
	SecurityFilterChain api(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver erreurs) throws Exception {
		return http
				.csrf(AbstractHttpConfigurer::disable) // pas de cookie : le jeton est dans l'en-tête Authorization
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(a -> a
						// Accessibles uniquement sur le réseau interne, la passerelle ne les route pas
						.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
						.requestMatchers("/v3/api-docs/**").permitAll()
						.requestMatchers("/actuator/**").hasRole("ADMIN_GLOBAL")
						.anyRequest().authenticated())
				.oauth2ResourceServer(o -> o
						.jwt(j -> j.jwtAuthenticationConverter(convertisseur()))
						.authenticationEntryPoint((requete, reponse, ex) -> {
							reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
							erreurs.resolveException(requete, reponse, null, ex);
						}))
				.exceptionHandling(e -> e
						.accessDeniedHandler((requete, reponse, ex) -> erreurs.resolveException(requete, reponse, null, ex)))
				.build();
	}

	/** Le claim "roles" devient les autorités Spring ROLE_xxx. */
	static JwtAuthenticationConverter convertisseur() {
		JwtAuthenticationConverter c = new JwtAuthenticationConverter();
		c.setJwtGrantedAuthoritiesConverter(SecuriteConfig::roles);
		return c;
	}

	public static Collection<GrantedAuthority> roles(Jwt jwt) {
		List<String> roles = jwt.getClaimAsStringList("roles");
		return roles == null ? List.of()
				: roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
	}
}

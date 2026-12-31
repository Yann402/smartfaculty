package com.isga.smartfaculty.gateway.securite;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import jakarta.servlet.DispatcherType;

/** Premier contrôle : pas de JWT valide, pas d'accès aux API. Les droits métier sont vérifiés par chaque service. */
@Configuration
public class SecuriteConfig {

	@Bean
	SecurityFilterChain passerelle(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver erreurs,
			@Value("${smartfaculty.limite-requetes-par-minute}") int limite) throws Exception {
		return http
				.csrf(AbstractHttpConfigurer::disable) // pas de cookie : le jeton est dans l'en-tête Authorization
				.cors(Customizer.withDefaults())
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(a -> a
						.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
						.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
						.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/docs/**").permitAll()
						.requestMatchers("/actuator/**", "/supervision/**").hasAuthority("ROLE_ADMIN_GLOBAL")
						.anyRequest().authenticated())
				.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertisseur()))
						.authenticationEntryPoint((requete, reponse, ex) -> {
							reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
							erreurs.resolveException(requete, reponse, null, ex);
						}))
				.exceptionHandling(e -> e
						.accessDeniedHandler((requete, reponse, ex) -> erreurs.resolveException(requete, reponse, null, ex)))
				.addFilterAfter(new LimiteRequetes(limite, erreurs), AnonymousAuthenticationFilter.class)
				.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${smartfaculty.origines-autorisees}") List<String> origines) {
		CorsConfiguration c = new CorsConfiguration();
		c.setAllowedOrigins(origines);
		c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
		c.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id"));
		c.setExposedHeaders(List.of("X-Correlation-Id", "Location", "Retry-After"));
		c.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", c);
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

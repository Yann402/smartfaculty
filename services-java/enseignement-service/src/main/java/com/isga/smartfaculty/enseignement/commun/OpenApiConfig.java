package com.isga.smartfaculty.enseignement.commun;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/** Swagger appelle l'API par la passerelle et se connecte avec OAuth2 (Authorization Code + PKCE). */
@Configuration
public class OpenApiConfig {

	@Bean
	OpenAPI documentation(@Value("${spring.application.name}") String nom,
			@Value("${PASSERELLE_URL:http://localhost:8080}") String passerelle,
			@Value("${OIDC_ISSUER:http://localhost:9000}") String issuer) {
		OAuthFlow flux = new OAuthFlow().authorizationUrl(issuer + "/oauth2/authorize")
				.tokenUrl(issuer + "/oauth2/token").scopes(new Scopes().addString("openid", "Identité"));
		return new OpenAPI().info(new Info().title("SmartFaculty - " + nom).version("1.0"))
				.addServersItem(new Server().url(passerelle))
				.components(new Components().addSecuritySchemes("oidc", new SecurityScheme()
						.type(SecurityScheme.Type.OAUTH2).flows(new OAuthFlows().authorizationCode(flux))))
				.addSecurityItem(new SecurityRequirement().addList("oidc"));
	}
}

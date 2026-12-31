package com.isga.smartfaculty.enseignement.feign;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.enseignement.commun.CorrelationFilter;

import feign.RequestInterceptor;
import feign.RequestTemplate;

/**
 * Transmet aux services appelés le JWT de l'utilisateur et le correlationId.
 * Le service appelé applique donc les droits de l'utilisateur réel, pas ceux d'un compte technique tout-puissant.
 */
@Component
public class PropagationIdentite implements RequestInterceptor {

	@Override
	public void apply(RequestTemplate requete) {
		String id = MDC.get(CorrelationFilter.CLE_MDC);
		if (id != null) {
			requete.header(CorrelationFilter.ENTETE, id);
		}
		if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken t) {
			requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + t.getToken().getTokenValue());
		}
	}
}

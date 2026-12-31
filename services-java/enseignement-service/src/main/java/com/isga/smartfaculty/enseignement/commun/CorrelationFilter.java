package com.isga.smartfaculty.enseignement.commun;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Reprend (ou crée) l'identifiant qui permet de suivre une même requête à travers tous les services. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {

	public static final String ENTETE = "X-Correlation-Id";
	public static final String CLE_MDC = "correlationId";
	private static final String INSTANCE = String.valueOf(System.getenv("HOSTNAME"));

	@Override
	protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain suite)
			throws ServletException, IOException {
		String id = requete.getHeader(ENTETE);
		// Valeur venant du client : on n'accepte qu'un format simple pour ne pas polluer les logs
		if (id == null || !id.matches("[A-Za-z0-9-]{1,64}")) {
			id = UUID.randomUUID().toString();
		}
		MDC.put(CLE_MDC, id);
		reponse.setHeader(ENTETE, id);
		reponse.setHeader("X-Instance", INSTANCE); // montre quelle instance a répondu (répartition de charge)
		try {
			suite.doFilter(requete, reponse);
		} finally {
			MDC.remove(CLE_MDC);
		}
	}
}

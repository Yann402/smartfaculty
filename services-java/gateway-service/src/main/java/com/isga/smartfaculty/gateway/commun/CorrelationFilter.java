package com.isga.smartfaculty.gateway.commun;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/** Reprend (ou crée) l'identifiant qui permet de suivre une même requête à travers tous les services. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {

	public static final String ENTETE = "X-Correlation-Id";
	public static final String CLE_MDC = "correlationId";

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
		try {
			suite.doFilter(new AvecCorrelation(requete, id), reponse);
		} finally {
			MDC.remove(CLE_MDC);
		}
	}

	/** Requête présentée au reste de la passerelle avec l'en-tête ajouté : il sera donc transmis aux services. */
	private static final class AvecCorrelation extends HttpServletRequestWrapper {

		private final String id;

		AvecCorrelation(HttpServletRequest requete, String id) {
			super(requete);
			this.id = id;
		}

		@Override
		public String getHeader(String nom) {
			return ENTETE.equalsIgnoreCase(nom) ? id : super.getHeader(nom);
		}

		@Override
		public Enumeration<String> getHeaders(String nom) {
			return ENTETE.equalsIgnoreCase(nom) ? Collections.enumeration(List.of(id)) : super.getHeaders(nom);
		}

		@Override
		public Enumeration<String> getHeaderNames() {
			Set<String> noms = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
			noms.addAll(Collections.list(super.getHeaderNames()));
			noms.add(ENTETE);
			return Collections.enumeration(noms);
		}
	}
}

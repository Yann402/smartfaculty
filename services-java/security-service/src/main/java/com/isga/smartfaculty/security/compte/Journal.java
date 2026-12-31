package com.isga.smartfaculty.security.compte;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.security.commun.CorrelationFilter;

/** Trace les opérations sensibles : qui, quoi, sur qui, quand. Jamais de mot de passe ni de jeton. */
@Component
public class Journal {

	private static final Logger log = LoggerFactory.getLogger(Journal.class);

	private final JdbcClient jdbc;

	public Journal(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void tracer(String acteur, String action, String cible) {
		log.info("SECURITE action={} acteur={} cible={}", action, nettoyer(acteur), nettoyer(cible));
		jdbc.sql("insert into journal_securite (acteur, action, cible, correlation_id) values (?, ?, ?, ?)")
				.params(nettoyer(acteur), action, nettoyer(cible), MDC.get(CorrelationFilter.CLE_MDC)).update();
	}

	@EventListener
	void connexion(InteractiveAuthenticationSuccessEvent e) {
		tracer(e.getAuthentication().getName(), "CONNEXION", null);
	}

	@EventListener
	void echec(AbstractAuthenticationFailureEvent e) {
		if (e.getAuthentication() instanceof UsernamePasswordAuthenticationToken a) {
			tracer(a.getName(), "ECHEC_CONNEXION", null);
		}
	}

	/** Le nom saisi vient de l'extérieur : on retire les retours à la ligne et on borne la longueur. */
	private static String nettoyer(String valeur) {
		if (valeur == null) {
			return null;
		}
		String v = valeur.replaceAll("[^A-Za-z0-9._@-]", "_");
		return v.length() > 60 ? v.substring(0, 60) : v;
	}
}

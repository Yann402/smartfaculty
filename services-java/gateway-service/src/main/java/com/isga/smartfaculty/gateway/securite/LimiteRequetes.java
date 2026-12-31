package com.isga.smartfaculty.gateway.securite;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.isga.smartfaculty.gateway.commun.MetierException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Limite le nombre de requêtes par utilisateur et par minute (fenêtre fixe, en mémoire).
 * Avec plusieurs instances de passerelle, il faudrait un compteur partagé (Redis par exemple).
 */
public class LimiteRequetes extends OncePerRequestFilter {

	private final int maximum;
	private final HandlerExceptionResolver erreurs;
	private volatile Fenetre fenetre = new Fenetre(0);

	public LimiteRequetes(int maximum, HandlerExceptionResolver erreurs) {
		this.maximum = maximum;
		this.erreurs = erreurs;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain suite)
			throws ServletException, IOException {
		Authentication a = SecurityContextHolder.getContext().getAuthentication();
		String cle = a != null && a.isAuthenticated() && !"anonymousUser".equals(a.getName()) ? a.getName()
				: requete.getRemoteAddr();
		if (compter(cle) > maximum) {
			reponse.setHeader("Retry-After", "60");
			erreurs.resolveException(requete, reponse, null, new MetierException(HttpStatus.TOO_MANY_REQUESTS,
					"TROP_DE_REQUETES", "Trop de requêtes, réessayez dans une minute."));
			return;
		}
		suite.doFilter(requete, reponse);
	}

	private int compter(String cle) {
		long minute = System.currentTimeMillis() / 60_000;
		Fenetre f = fenetre;
		if (f.minute() != minute) {
			synchronized (this) {
				if (fenetre.minute() != minute) {
					fenetre = new Fenetre(minute); // les anciens compteurs sont abandonnés : pas de fuite mémoire
				}
				f = fenetre;
			}
		}
		return f.compteurs().computeIfAbsent(cle, k -> new AtomicInteger()).incrementAndGet();
	}

	private record Fenetre(long minute, Map<String, AtomicInteger> compteurs) {
		Fenetre(long minute) {
			this(minute, new ConcurrentHashMap<>());
		}
	}
}

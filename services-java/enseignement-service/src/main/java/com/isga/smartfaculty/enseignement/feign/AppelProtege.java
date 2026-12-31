package com.isga.smartfaculty.enseignement.feign;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.enseignement.commun.MetierException;

import feign.FeignException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * Entoure un appel Feign d'un Circuit Breaker et d'une cloison (Bulkhead), un de chaque par service distant.
 * Seuils : config-repository/enseignement-service.yml.
 */
@Component
public class AppelProtege {

	private static final Logger log = LoggerFactory.getLogger(AppelProtege.class);

	private final CircuitBreakerRegistry circuits;
	private final BulkheadRegistry cloisons;

	public AppelProtege(CircuitBreakerRegistry circuits, BulkheadRegistry cloisons) {
		this.circuits = circuits;
		this.cloisons = cloisons;
	}

	/**
	 * Seul un vrai 404 signifie "n'existe pas". Panne, délai dépassé, 5xx ou circuit ouvert signifient
	 * "on ne sait pas" : 503. Il n'y a volontairement aucune valeur de repli.
	 */
	public <T> T executer(String service, Supplier<T> appel, String codeIntrouvable, String messageIntrouvable) {
		CircuitBreaker circuit = circuits.circuitBreaker(service);
		try {
			// Une réponse 4xx prouve que le service fonctionne : elle est rendue comme résultat, donc comptée en succès
			Reponse<T> r = cloisons.bulkhead(service)
					.executeSupplier(() -> circuit.executeSupplier(() -> Reponse.obtenir(appel)));
			if (r.erreurClient() == null) {
				return r.valeur();
			}
			throw switch (r.erreurClient().status()) {
			case 404 -> MetierException.introuvable(codeIntrouvable, messageIntrouvable);
			case 401, 403 -> new AccessDeniedException("Refusé par " + service);
			default -> r.erreurClient();
			};
		} catch (CallNotPermittedException ex) {
			log.warn("Circuit {} ouvert : appel bloqué", service);
			throw indisponible("CIRCUIT_OUVERT", service);
		} catch (BulkheadFullException ex) {
			log.warn("Cloison {} pleine", service);
			throw indisponible("SERVICE_SATURE", service);
		} catch (FeignException ex) {
			log.warn("Appel à {} en échec (statut {}, circuit {}) : {}", service, ex.status(), circuit.getState(),
					ex.getMessage());
			throw indisponible("SERVICE_INDISPONIBLE", service);
		}
	}

	private static MetierException indisponible(String code, String service) {
		return MetierException.indisponible(code,
				"Vérification impossible, " + service + " est indisponible. Aucune affectation n'a été enregistrée.");
	}

	private record Reponse<T>(T valeur, FeignException.FeignClientException erreurClient) {

		static <T> Reponse<T> obtenir(Supplier<T> appel) {
			try {
				return new Reponse<>(appel.get(), null);
			} catch (FeignException.FeignClientException ex) {
				return new Reponse<>(null, ex);
			}
		}
	}
}

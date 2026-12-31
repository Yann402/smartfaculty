package com.isga.smartfaculty.enseignement.commun;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Toutes les erreurs sortent au format Problem Details (RFC 9457) avec un code métier et le correlationId. */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GestionErreurs.class);

	@ExceptionHandler(MetierException.class)
	ProblemDetail metier(MetierException ex) {
		return probleme(ex.getStatut(), ex.getCode(), ex.getMessage());
	}

	/** Filet de sécurité : deux requêtes simultanées peuvent passer le contrôle applicatif, pas la contrainte SQL. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail integrite(DataIntegrityViolationException ex) {
		log.warn("Contrainte de base violée : {}", ex.getMostSpecificCause().getMessage());
		return probleme(HttpStatus.CONFLICT, "CONTRAINTE_VIOLEE", "Cette donnée existe déjà ou est incohérente.");
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	ProblemDetail concurrence(OptimisticLockingFailureException ex) {
		return probleme(HttpStatus.CONFLICT, "MODIFICATION_CONCURRENTE",
				"La donnée a été modifiée entre-temps, rechargez-la puis réessayez.");
	}

	@ExceptionHandler(PropertyReferenceException.class)
	ProblemDetail triInvalide(PropertyReferenceException ex) {
		return probleme(HttpStatus.BAD_REQUEST, "TRI_INVALIDE", "Champ de tri inconnu : " + ex.getPropertyName());
	}

	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail nonAuthentifie(AuthenticationException ex) {
		return probleme(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Jeton absent, invalide ou expiré.");
	}

	@ExceptionHandler(AccessDeniedException.class)
	ProblemDetail interdit(AccessDeniedException ex) {
		return probleme(HttpStatus.FORBIDDEN, "ACCES_REFUSE", "Opération hors de vos droits ou de votre périmètre.");
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail inattendue(Exception ex) {
		log.error("Erreur inattendue", ex); // la trace reste dans les logs, jamais dans la réponse
		return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE", "Une erreur interne est survenue.");
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, String> champs = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors().forEach(e -> champs.putIfAbsent(e.getField(), e.getDefaultMessage()));
		ProblemDetail p = probleme(HttpStatus.BAD_REQUEST, "ENTREE_INVALIDE", "La requête contient des champs invalides.");
		p.setProperty("champs", champs);
		return ResponseEntity.badRequest().body(p);
	}

	/** Erreurs Spring MVC (JSON illisible, paramètre au mauvais format...) : même enrichissement. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ResponseEntity<Object> r = super.handleExceptionInternal(ex, body, headers, status, request);
		if (r != null && r.getBody() instanceof ProblemDetail p) {
			p.setProperty("code", status.is4xxClientError() ? "REQUETE_INVALIDE" : "ERREUR_INTERNE");
			p.setProperty("correlationId", MDC.get(CorrelationFilter.CLE_MDC));
		}
		return r;
	}

	private ProblemDetail probleme(HttpStatus statut, String code, String message) {
		ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, message);
		p.setProperty("code", code);
		p.setProperty("correlationId", MDC.get(CorrelationFilter.CLE_MDC));
		return p;
	}
}

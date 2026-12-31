package com.isga.smartfaculty.enseignement.commun;

import org.springframework.http.HttpStatus;

/** Erreur métier : porte le statut HTTP et un code stable que le frontend peut tester. */
public class MetierException extends RuntimeException {

	private final HttpStatus statut;
	private final String code;

	public MetierException(HttpStatus statut, String code, String message) {
		super(message);
		this.statut = statut;
		this.code = code;
	}

	public static MetierException introuvable(String code, String message) {
		return new MetierException(HttpStatus.NOT_FOUND, code, message);
	}

	public static MetierException conflit(String code, String message) {
		return new MetierException(HttpStatus.CONFLICT, code, message);
	}

	public static MetierException indisponible(String code, String message) {
		return new MetierException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
	}

	public HttpStatus getStatut() {
		return statut;
	}

	public String getCode() {
		return code;
	}
}

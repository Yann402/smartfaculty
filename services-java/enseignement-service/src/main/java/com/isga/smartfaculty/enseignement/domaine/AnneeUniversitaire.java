package com.isga.smartfaculty.enseignement.domaine;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;

import com.isga.smartfaculty.enseignement.commun.MetierException;

/** Valeur "2026-2027" : deux années consécutives. */
public record AnneeUniversitaire(String valeur) {

	public AnneeUniversitaire {
		boolean valide = valeur != null && valeur.matches("[0-9]{4}-[0-9]{4}")
				&& Integer.parseInt(valeur.substring(5)) == Integer.parseInt(valeur.substring(0, 4)) + 1;
		if (!valide) {
			throw new MetierException(HttpStatus.BAD_REQUEST, "ANNEE_INVALIDE",
					"L'année universitaire doit avoir la forme 2026-2027.");
		}
	}

	public LocalDate debut() {
		return LocalDate.of(Integer.parseInt(valeur.substring(0, 4)), 9, 1);
	}

	public LocalDate fin() {
		return LocalDate.of(Integer.parseInt(valeur.substring(5)), 8, 31);
	}
}

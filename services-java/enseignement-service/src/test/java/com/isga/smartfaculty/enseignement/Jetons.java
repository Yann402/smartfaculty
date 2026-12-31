package com.isga.smartfaculty.enseignement;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.Arrays;
import java.util.List;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.isga.smartfaculty.enseignement.securite.SecuriteConfig;

/** Fabrique des utilisateurs de test avec un rôle et un périmètre. */
public final class Jetons {

	private Jetons() {
	}

	public static RequestPostProcessor adminGlobal() {
		return utilisateur("ADMIN_GLOBAL", null, null, null);
	}

	public static RequestPostProcessor adminFaculte(String faculte) {
		return utilisateur("ADMIN_FACULTE", faculte, null, null);
	}

	public static RequestPostProcessor coordinateur(String faculte, String filiere) {
		return utilisateur("COORDINATEUR", faculte, filiere, null);
	}

	public static RequestPostProcessor enseignant(String faculte, String professeurId) {
		return utilisateur("ENSEIGNANT", faculte, null, professeurId);
	}

	public static RequestPostProcessor etudiant(String filiere) {
		return utilisateur("ETUDIANT", null, filiere, null);
	}

	private static RequestPostProcessor utilisateur(String role, String faculte, String filiere, String professeur) {
		return jwt().jwt(j -> {
			j.subject("test").claim("roles", List.of(role)).claim("facultes", liste(faculte)).claim("filieres", liste(filiere));
			if (professeur != null) {
				j.claim("professeur_id", professeur);
			}
		}).authorities(SecuriteConfig::roles);
	}

	private static List<String> liste(String... ids) {
		return Arrays.stream(ids).filter(x -> x != null).toList();
	}
}

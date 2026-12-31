package com.isga.smartfaculty.filiere.depot;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/** Petites Specifications réutilisables : un filtre à null est simplement ignoré. */
public final class Filtres {

	private Filtres() {
	}

	/** Égalité sur un chemin, par exemple "semestre.filiere.id". */
	public static <T> Specification<T> egal(String chemin, Object valeur) {
		return (racine, requete, cb) -> valeur == null ? null : cb.equal(suivre(racine, chemin), valeur);
	}

	/** Le mot-clé est contenu dans au moins un des champs, sans tenir compte de la casse. */
	public static <T> Specification<T> contient(String mot, String... champs) {
		return (racine, requete, cb) -> {
			if (mot == null || mot.isBlank()) {
				return null;
			}
			String litteral = mot.trim().toLowerCase(Locale.ROOT)
					.replace("!", "!!").replace("%", "!%").replace("_", "!_");
			Predicate[] ou = new Predicate[champs.length];
			for (int i = 0; i < champs.length; i++) {
				ou[i] = cb.like(cb.lower(racine.get(champs[i])), "%" + litteral + "%", '!');
			}
			return cb.or(ou);
		};
	}

	private static Path<?> suivre(Path<?> depart, String chemin) {
		Path<?> p = depart;
		for (String segment : chemin.split("\\.")) {
			p = p.get(segment);
		}
		return p;
	}
}

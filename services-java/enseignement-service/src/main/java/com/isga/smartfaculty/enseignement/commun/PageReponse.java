package com.isga.smartfaculty.enseignement.commun;

import java.util.List;

import org.springframework.data.domain.Page;

/** Format de pagination commun à toutes les API (stable, indépendant de Spring Data). */
public record PageReponse<T>(List<T> contenu, int page, int taille, long totalElements, int totalPages) {

	public static <T> PageReponse<T> de(Page<T> p) {
		return new PageReponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
	}
}

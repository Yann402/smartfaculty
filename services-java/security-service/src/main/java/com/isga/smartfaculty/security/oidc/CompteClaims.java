package com.isga.smartfaculty.security.oidc;

import org.hibernate.Hibernate;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.security.compte.Compte;
import com.isga.smartfaculty.security.compte.CompteRepository;

/** Relit le compte au moment d'émettre un jeton : une session ouverte ne suffit pas si le compte a été désactivé. */
@Component
class CompteClaims {

	private final CompteRepository comptes;

	CompteClaims(CompteRepository comptes) {
		this.comptes = comptes;
	}

	@Transactional(readOnly = true)
	public Compte compteActif(String nomUtilisateur) {
		Compte c = comptes.findByNomUtilisateur(nomUtilisateur).filter(Compte::isActif)
				.orElseThrow(() -> new OAuth2AuthenticationException(OAuth2ErrorCodes.ACCESS_DENIED));
		Hibernate.initialize(c.getRoles());
		Hibernate.initialize(c.getFacultes());
		Hibernate.initialize(c.getFilieres());
		return c;
	}
}

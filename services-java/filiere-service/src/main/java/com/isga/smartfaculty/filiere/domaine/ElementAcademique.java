package com.isga.smartfaculty.filiere.domaine;

import com.isga.smartfaculty.filiere.commun.EntiteBase;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

/** Statut partagé par les cinq niveaux du référentiel. */
@MappedSuperclass
public abstract class ElementAcademique extends EntiteBase {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Statut statut = Statut.ACTIF;

	/** Élément du niveau supérieur, ou null pour une faculté. */
	public abstract ElementAcademique parent();

	public boolean estActif() {
		return statut == Statut.ACTIF;
	}

	public Statut getStatut() {
		return statut;
	}

	public void setStatut(Statut statut) {
		this.statut = statut;
	}
}

package com.isga.smartfaculty.professeur.domaine;

import com.isga.smartfaculty.professeur.commun.EntiteBase;

import jakarta.persistence.Entity;

@Entity
public class Specialite extends EntiteBase {

	private String libelle;

	protected Specialite() {
		// requis par JPA
	}

	public Specialite(String libelle) {
		this.libelle = libelle;
	}

	public String getLibelle() {
		return libelle;
	}
}

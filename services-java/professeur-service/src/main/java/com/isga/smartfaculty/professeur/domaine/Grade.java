package com.isga.smartfaculty.professeur.domaine;

import com.isga.smartfaculty.professeur.commun.EntiteBase;

import jakarta.persistence.Entity;

@Entity
public class Grade extends EntiteBase {

	private String code;
	private String libelle;

	protected Grade() {
		// requis par JPA
	}

	public Grade(String code, String libelle) {
		this.code = code;
		this.libelle = libelle;
	}

	public String getCode() {
		return code;
	}

	public String getLibelle() {
		return libelle;
	}
}

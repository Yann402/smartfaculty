package com.isga.smartfaculty.filiere.domaine;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "faculte")
public class Faculte extends ElementAcademique {

	private String code;
	private String nom;
	private String ville;

	protected Faculte() {
		// requis par JPA
	}

	public Faculte(String code, String nom, String ville) {
		modifier(code, nom, ville);
	}

	public void modifier(String code, String nom, String ville) {
		this.code = code;
		this.nom = nom;
		this.ville = ville;
	}

	@Override
	public ElementAcademique parent() {
		return null;
	}

	public String getCode() {
		return code;
	}

	public String getNom() {
		return nom;
	}

	public String getVille() {
		return ville;
	}
}

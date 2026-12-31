package com.isga.smartfaculty.filiere.domaine;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "departement")
public class Departement extends ElementAcademique {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "faculte_id", updatable = false)
	private Faculte faculte;

	private String code;
	private String nom;

	protected Departement() {
		// requis par JPA
	}

	public Departement(Faculte faculte, String code, String nom) {
		this.faculte = faculte;
		modifier(code, nom);
	}

	public void modifier(String code, String nom) {
		this.code = code;
		this.nom = nom;
	}

	@Override
	public ElementAcademique parent() {
		return faculte;
	}

	public Faculte getFaculte() {
		return faculte;
	}

	public String getCode() {
		return code;
	}

	public String getNom() {
		return nom;
	}
}

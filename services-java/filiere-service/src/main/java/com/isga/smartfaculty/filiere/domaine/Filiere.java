package com.isga.smartfaculty.filiere.domaine;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "filiere")
public class Filiere extends ElementAcademique {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "departement_id", updatable = false)
	private Departement departement;

	private String code;
	private String intitule;
	private String niveau;

	protected Filiere() {
		// requis par JPA
	}

	public Filiere(Departement departement, String code, String intitule, String niveau) {
		this.departement = departement;
		modifier(code, intitule, niveau);
	}

	public void modifier(String code, String intitule, String niveau) {
		this.code = code;
		this.intitule = intitule;
		this.niveau = niveau;
	}

	@Override
	public ElementAcademique parent() {
		return departement;
	}

	public Departement getDepartement() {
		return departement;
	}

	public String getCode() {
		return code;
	}

	public String getIntitule() {
		return intitule;
	}

	public String getNiveau() {
		return niveau;
	}
}

package com.isga.smartfaculty.filiere.domaine;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "semestre")
public class Semestre extends ElementAcademique {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "filiere_id", updatable = false)
	private Filiere filiere;

	private int numero;
	private String intitule;

	protected Semestre() {
		// requis par JPA
	}

	public Semestre(Filiere filiere, int numero, String intitule) {
		this.filiere = filiere;
		modifier(numero, intitule);
	}

	public void modifier(int numero, String intitule) {
		this.numero = numero;
		this.intitule = intitule;
	}

	@Override
	public ElementAcademique parent() {
		return filiere;
	}

	public Filiere getFiliere() {
		return filiere;
	}

	public int getNumero() {
		return numero;
	}

	public String getIntitule() {
		return intitule;
	}
}

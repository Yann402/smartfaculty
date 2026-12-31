package com.isga.smartfaculty.filiere.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Module administratif (le contenu pédagogique appartient au service .NET). */
@Entity
@Table(name = "module")
public class ModuleAcademique extends ElementAcademique {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "semestre_id", updatable = false)
	private Semestre semestre;

	private String code;
	private String intitule;
	private int credits;
	@Column(name = "volume_cours")
	private int volumeCours;
	@Column(name = "volume_td")
	private int volumeTd;
	@Column(name = "volume_tp")
	private int volumeTp;

	protected ModuleAcademique() {
		// requis par JPA
	}

	public ModuleAcademique(Semestre semestre, String code, String intitule, int credits, int volumeCours, int volumeTd, int volumeTp) {
		this.semestre = semestre;
		modifier(code, intitule, credits, volumeCours, volumeTd, volumeTp);
	}

	public void modifier(String code, String intitule, int credits, int volumeCours, int volumeTd, int volumeTp) {
		this.code = code;
		this.intitule = intitule;
		this.credits = credits;
		this.volumeCours = volumeCours;
		this.volumeTd = volumeTd;
		this.volumeTp = volumeTp;
	}

	@Override
	public ElementAcademique parent() {
		return semestre;
	}

	public Semestre getSemestre() {
		return semestre;
	}

	public String getCode() {
		return code;
	}

	public String getIntitule() {
		return intitule;
	}

	public int getCredits() {
		return credits;
	}

	public int getVolumeCours() {
		return volumeCours;
	}

	public int getVolumeTd() {
		return volumeTd;
	}

	public int getVolumeTp() {
		return volumeTp;
	}
}

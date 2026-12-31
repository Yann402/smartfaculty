package com.isga.smartfaculty.professeur.domaine;

import java.time.LocalDate;
import java.util.UUID;

import com.isga.smartfaculty.professeur.commun.EntiteBase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** Rattachement daté à une faculté. On le clôture, on ne le supprime pas : l'historique est conservé. */
@Entity
public class Affiliation extends EntiteBase {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "professeur_id", updatable = false)
	private Professeur professeur;

	@Column(name = "faculte_id")
	private UUID faculteId;

	@Column(name = "departement_id")
	private UUID departementId;

	@Column(name = "date_debut")
	private LocalDate dateDebut;

	@Column(name = "date_fin")
	private LocalDate dateFin;

	protected Affiliation() {
		// requis par JPA
	}

	Affiliation(Professeur professeur, UUID faculteId, UUID departementId, LocalDate dateDebut, LocalDate dateFin) {
		this.professeur = professeur;
		this.faculteId = faculteId;
		this.departementId = departementId;
		this.dateDebut = dateDebut;
		this.dateFin = dateFin;
	}

	/** Deux périodes se chevauchent si chacune commence avant la fin de l'autre (fin absente = illimitée). */
	boolean chevauche(LocalDate debut, LocalDate fin) {
		return (fin == null || !dateDebut.isAfter(fin)) && (dateFin == null || !debut.isAfter(dateFin));
	}

	void cloturer(LocalDate fin) {
		this.dateFin = fin;
	}

	public UUID getFaculteId() {
		return faculteId;
	}

	public UUID getDepartementId() {
		return departementId;
	}

	public LocalDate getDateDebut() {
		return dateDebut;
	}

	public LocalDate getDateFin() {
		return dateFin;
	}
}

package com.isga.smartfaculty.professeur.domaine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import com.isga.smartfaculty.professeur.commun.EntiteBase;
import com.isga.smartfaculty.professeur.commun.MetierException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

/** Racine de l'agrégat : les affiliations ne se modifient qu'à travers le professeur. */
@Entity
public class Professeur extends EntiteBase {

	private String matricule;
	private String nom;
	private String prenom;

	@Column(name = "email_professionnel")
	private String emailProfessionnel;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "grade_id")
	private Grade grade;

	/** Compte de connexion (security-service), facultatif. */
	@Column(name = "user_id")
	private UUID userId;

	@Enumerated(EnumType.STRING)
	private StatutProfesseur statut = StatutProfesseur.ACTIF;

	@ManyToMany
	@JoinTable(name = "professeur_specialite", joinColumns = @JoinColumn(name = "professeur_id"),
			inverseJoinColumns = @JoinColumn(name = "specialite_id"))
	@BatchSize(size = 50)
	private Set<Specialite> specialites = new HashSet<>();

	@OneToMany(mappedBy = "professeur", cascade = CascadeType.ALL)
	@BatchSize(size = 50)
	private List<Affiliation> affiliations = new ArrayList<>();

	protected Professeur() {
		// requis par JPA
	}

	public Professeur(String matricule) {
		this.matricule = matricule;
	}

	public void modifier(String nom, String prenom, String email, Grade grade, UUID userId, Set<Specialite> specialites) {
		this.nom = nom;
		this.prenom = prenom;
		this.emailProfessionnel = email;
		this.grade = grade;
		this.userId = userId;
		this.specialites.clear();
		this.specialites.addAll(specialites);
		marquerModifie();
	}

	public void affilier(UUID faculteId, UUID departementId, LocalDate debut, LocalDate fin) {
		if (fin != null && fin.isBefore(debut)) {
			throw MetierException.conflit("DATES_INCOHERENTES", "La date de fin précède la date de début.");
		}
		boolean doublon = affiliations.stream().anyMatch(a -> a.getFaculteId().equals(faculteId)
				&& Objects.equals(a.getDepartementId(), departementId) && a.chevauche(debut, fin));
		if (doublon) {
			throw MetierException.conflit("AFFILIATION_EN_DOUBLE",
					"Une affiliation à ce département couvre déjà cette période.");
		}
		affiliations.add(new Affiliation(this, faculteId, departementId, debut, fin));
		marquerModifie();
	}

	public void cloturerAffiliation(UUID affiliationId, LocalDate fin) {
		Affiliation a = affiliations.stream().filter(x -> x.getId().equals(affiliationId)).findFirst()
				.orElseThrow(() -> MetierException.introuvable("AFFILIATION_INTROUVABLE",
						"Affiliation introuvable : " + affiliationId));
		if (fin.isBefore(a.getDateDebut())) {
			throw MetierException.conflit("DATES_INCOHERENTES", "La date de fin précède la date de début.");
		}
		a.cloturer(fin);
		marquerModifie();
	}

	public void setStatut(StatutProfesseur statut) {
		this.statut = statut;
	}

	public String getMatricule() {
		return matricule;
	}

	public String getNom() {
		return nom;
	}

	public String getPrenom() {
		return prenom;
	}

	public String getEmailProfessionnel() {
		return emailProfessionnel;
	}

	public Grade getGrade() {
		return grade;
	}

	public UUID getUserId() {
		return userId;
	}

	public StatutProfesseur getStatut() {
		return statut;
	}

	public Set<Specialite> getSpecialites() {
		return specialites;
	}

	public List<Affiliation> getAffiliations() {
		return affiliations;
	}
}

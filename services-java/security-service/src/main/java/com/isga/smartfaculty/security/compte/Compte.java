package com.isga.smartfaculty.security.compte;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.isga.smartfaculty.security.commun.EntiteBase;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;

/** Compte de connexion. Les données métier de l'enseignant restent dans professeur-service. */
@Entity
public class Compte extends EntiteBase {

	@Column(name = "nom_utilisateur", updatable = false)
	private String nomUtilisateur;

	@Column(name = "nom_affiche")
	private String nomAffiche;

	private String email;

	@Column(name = "mot_de_passe")
	private String motDePasse;

	@Column(name = "professeur_id")
	private UUID professeurId;

	private boolean actif = true;

	@ElementCollection
	@CollectionTable(name = "compte_role", joinColumns = @JoinColumn(name = "compte_id"))
	@Column(name = "role")
	@Enumerated(EnumType.STRING)
	private Set<Role> roles = EnumSet.noneOf(Role.class);

	@ElementCollection
	@CollectionTable(name = "compte_faculte", joinColumns = @JoinColumn(name = "compte_id"))
	@Column(name = "faculte_id")
	private Set<UUID> facultes = new HashSet<>();

	@ElementCollection
	@CollectionTable(name = "compte_filiere", joinColumns = @JoinColumn(name = "compte_id"))
	@Column(name = "filiere_id")
	private Set<UUID> filieres = new HashSet<>();

	protected Compte() {
		// requis par JPA
	}

	public Compte(String nomUtilisateur, String motDePasseHache) {
		this.nomUtilisateur = nomUtilisateur;
		this.motDePasse = motDePasseHache;
	}

	public void modifier(String nomAffiche, String email, UUID professeurId, Set<Role> roles, Set<UUID> facultes,
			Set<UUID> filieres) {
		this.nomAffiche = nomAffiche;
		this.email = email;
		this.professeurId = professeurId;
		remplacer(this.roles, roles);
		remplacer(this.facultes, facultes);
		remplacer(this.filieres, filieres);
		marquerModifie();
	}

	private static <T> void remplacer(Set<T> cible, Set<T> valeurs) {
		cible.clear();
		if (valeurs != null) {
			cible.addAll(valeurs);
		}
	}

	public void setMotDePasse(String hache) {
		this.motDePasse = hache;
	}

	public void setActif(boolean actif) {
		this.actif = actif;
	}

	public String getNomUtilisateur() {
		return nomUtilisateur;
	}

	public String getNomAffiche() {
		return nomAffiche;
	}

	public String getEmail() {
		return email;
	}

	public String getMotDePasse() {
		return motDePasse;
	}

	public UUID getProfesseurId() {
		return professeurId;
	}

	public boolean isActif() {
		return actif;
	}

	public Set<Role> getRoles() {
		return roles;
	}

	public Set<UUID> getFacultes() {
		return facultes;
	}

	public Set<UUID> getFilieres() {
		return filieres;
	}
}

package com.isga.smartfaculty.enseignement.domaine;

import java.util.UUID;

import com.isga.smartfaculty.enseignement.commun.EntiteBase;
import com.isga.smartfaculty.enseignement.commun.MetierException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Intervention d'un professeur dans un module pendant une année universitaire. */
@Entity
public class Enseignement extends EntiteBase {

	@Column(name = "module_id")
	private UUID moduleId;

	@Column(name = "professeur_id")
	private UUID professeurId;

	@Column(name = "semestre_id")
	private UUID semestreId;

	@Column(name = "filiere_id")
	private UUID filiereId;

	@Column(name = "faculte_id")
	private UUID faculteId;

	@Column(name = "annee_universitaire")
	private String anneeUniversitaire;

	@Enumerated(EnumType.STRING)
	private TypeEnseignement type;

	private String groupe;

	@Column(name = "volume_horaire")
	private int volumeHoraire;

	@Enumerated(EnumType.STRING)
	private StatutEnseignement statut = StatutEnseignement.ACTIVE;

	/** Code de la règle qui n'est plus respectée, si l'affectation est à réexaminer. */
	@Column(name = "motif_reexamen")
	private String motifReexamen;

	protected Enseignement() {
		// requis par JPA
	}

	/** Toute affectation passe par ici : impossible d'en créer une sans avoir contrôlé les règles métier. */
	public static Enseignement affecter(ModuleReference module, ProfesseurReference professeur, AnneeUniversitaire annee,
			TypeEnseignement type, String groupe, int volumeHoraire) {
		Enseignement e = new Enseignement();
		e.appliquer(module, professeur, annee, type, groupe, volumeHoraire);
		return e;
	}

	public void modifier(ModuleReference module, ProfesseurReference professeur, AnneeUniversitaire annee,
			TypeEnseignement type, String groupe, int volumeHoraire) {
		if (statut == StatutEnseignement.ANNULEE) {
			throw MetierException.conflit("AFFECTATION_ANNULEE", "Une affectation annulée n'est plus modifiable.");
		}
		appliquer(module, professeur, annee, type, groupe, volumeHoraire);
		statut = StatutEnseignement.ACTIVE; // revalidée : elle n'est plus à réexaminer
		motifReexamen = null;
	}

	public void annuler() {
		statut = StatutEnseignement.ANNULEE;
	}

	/**
	 * Contrôle après coup, quand le module ou le professeur a changé (V2).
	 * On n'annule rien automatiquement : un administrateur décidera.
	 */
	public boolean reexaminer(ModuleReference module, ProfesseurReference professeur) {
		if (statut != StatutEnseignement.ACTIVE) {
			return false;
		}
		String motif = refus(module, professeur, new AnneeUniversitaire(anneeUniversitaire));
		if (motif == null) {
			return false;
		}
		statut = StatutEnseignement.A_REEXAMINER;
		motifReexamen = motif;
		return true;
	}

	/** Règles d'affectation, écrites une seule fois. Renvoie le code de la règle violée, ou null si tout est correct. */
	private static String refus(ModuleReference module, ProfesseurReference professeur, AnneeUniversitaire annee) {
		if (!professeur.actif()) {
			return "PROFESSEUR_INACTIF";
		}
		if (!module.actif()) {
			return "MODULE_INACTIF";
		}
		return professeur.habilitePour(module.faculteId(), annee) ? null : "PERIMETRE_INCOMPATIBLE";
	}

	private void appliquer(ModuleReference module, ProfesseurReference professeur, AnneeUniversitaire annee,
			TypeEnseignement type, String groupe, int volumeHoraire) {
		String refus = refus(module, professeur, annee);
		if (refus != null) {
			throw MetierException.conflit(refus, switch (refus) {
			case "PROFESSEUR_INACTIF" -> "Le professeur est inactif.";
			case "MODULE_INACTIF" -> "Le module est archivé.";
			default -> "Le professeur n'est pas affilié à la faculté du module pour cette année.";
			});
		}
		this.moduleId = module.id();
		this.professeurId = professeur.id();
		this.semestreId = module.semestreId();
		this.filiereId = module.filiereId();
		this.faculteId = module.faculteId();
		this.anneeUniversitaire = annee.valeur();
		this.type = type;
		this.groupe = groupe;
		this.volumeHoraire = volumeHoraire;
	}

	public UUID getModuleId() {
		return moduleId;
	}

	public UUID getProfesseurId() {
		return professeurId;
	}

	public UUID getSemestreId() {
		return semestreId;
	}

	public UUID getFiliereId() {
		return filiereId;
	}

	public UUID getFaculteId() {
		return faculteId;
	}

	public String getAnneeUniversitaire() {
		return anneeUniversitaire;
	}

	public TypeEnseignement getType() {
		return type;
	}

	public String getGroupe() {
		return groupe;
	}

	public int getVolumeHoraire() {
		return volumeHoraire;
	}

	public String getMotifReexamen() {
		return motifReexamen;
	}

	public StatutEnseignement getStatut() {
		return statut;
	}
}

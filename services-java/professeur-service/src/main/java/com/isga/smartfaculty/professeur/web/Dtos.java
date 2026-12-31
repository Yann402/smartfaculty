package com.isga.smartfaculty.professeur.web;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.isga.smartfaculty.professeur.domaine.Affiliation;
import com.isga.smartfaculty.professeur.domaine.Grade;
import com.isga.smartfaculty.professeur.domaine.Professeur;
import com.isga.smartfaculty.professeur.domaine.Specialite;
import com.isga.smartfaculty.professeur.domaine.StatutProfesseur;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Contrats de l'API : les entités JPA ne sortent jamais du service. */
public final class Dtos {

	private Dtos() {
	}

	public record GradeRequete(@NotBlank @Size(max = 20) String code, @NotBlank @Size(max = 100) String libelle) {
	}

	public record GradeReponse(UUID id, String code, String libelle) {
		public static GradeReponse de(Grade g) {
			return new GradeReponse(g.getId(), g.getCode(), g.getLibelle());
		}
	}

	public record SpecialiteRequete(@NotBlank @Size(max = 100) String libelle) {
	}

	public record SpecialiteReponse(UUID id, String libelle) {
		public static SpecialiteReponse de(Specialite s) {
			return new SpecialiteReponse(s.getId(), s.getLibelle());
		}
	}

	public record AffiliationRequete(@NotNull UUID faculteId, UUID departementId, @NotNull LocalDate dateDebut,
			LocalDate dateFin) {
	}

	public record ClotureRequete(@NotNull LocalDate dateFin) {
	}

	public record AffiliationReponse(UUID id, UUID faculteId, UUID departementId, LocalDate dateDebut,
			LocalDate dateFin) {
		static AffiliationReponse de(Affiliation a) {
			return new AffiliationReponse(a.getId(), a.getFaculteId(), a.getDepartementId(), a.getDateDebut(),
					a.getDateFin());
		}
	}

	public record ProfesseurCreation(@NotBlank @Size(max = 30) String matricule, @NotBlank @Size(max = 100) String nom,
			@NotBlank @Size(max = 100) String prenom, @NotBlank @Email @Size(max = 150) String emailProfessionnel,
			@NotNull UUID gradeId, UUID userId, Set<@NotNull UUID> specialiteIds,
			List<@NotNull @Valid AffiliationRequete> affiliations) {
	}

	/** Le matricule n'est pas modifiable ; les affiliations ont leurs propres routes. */
	public record ProfesseurModification(@NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom,
			@NotBlank @Email @Size(max = 150) String emailProfessionnel, @NotNull UUID gradeId, UUID userId,
			Set<@NotNull UUID> specialiteIds) {
	}

	public record StatutRequete(@NotNull StatutProfesseur statut) {
	}

	public record ProfesseurReponse(UUID id, String matricule, String nom, String prenom, String emailProfessionnel,
			GradeReponse grade, UUID userId, StatutProfesseur statut, List<SpecialiteReponse> specialites,
			List<AffiliationReponse> affiliations, long version) {
		public static ProfesseurReponse de(Professeur p) {
			return new ProfesseurReponse(p.getId(), p.getMatricule(), p.getNom(), p.getPrenom(),
					p.getEmailProfessionnel(), GradeReponse.de(p.getGrade()), p.getUserId(), p.getStatut(),
					p.getSpecialites().stream().map(SpecialiteReponse::de).toList(),
					p.getAffiliations().stream().map(AffiliationReponse::de).toList(), p.getVersion());
		}
	}
}

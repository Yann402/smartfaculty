package com.isga.smartfaculty.filiere.web;

import java.util.List;
import java.util.UUID;

import com.isga.smartfaculty.filiere.domaine.Departement;
import com.isga.smartfaculty.filiere.domaine.Faculte;
import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;
import com.isga.smartfaculty.filiere.domaine.Semestre;
import com.isga.smartfaculty.filiere.domaine.Statut;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Contrats de l'API : les entités JPA ne sortent jamais du service. */
public final class Dtos {

	private Dtos() {
	}

	public record StatutRequete(@NotNull Statut statut) {
	}

	// ---------- Faculté ----------
	public record FaculteRequete(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String nom,
			@NotBlank @Size(max = 100) String ville) {
	}

	public record FaculteReponse(UUID id, String code, String nom, String ville, Statut statut, long version) {
		public static FaculteReponse de(Faculte f) {
			return new FaculteReponse(f.getId(), f.getCode(), f.getNom(), f.getVille(), f.getStatut(), f.getVersion());
		}
	}

	// ---------- Département ----------
	public record DepartementCreation(@NotNull UUID faculteId, @NotBlank @Size(max = 30) String code,
			@NotBlank @Size(max = 150) String nom) {
	}

	public record DepartementModification(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String nom) {
	}

	public record DepartementReponse(UUID id, String code, String nom, UUID faculteId, Statut statut, long version) {
		public static DepartementReponse de(Departement d) {
			return new DepartementReponse(d.getId(), d.getCode(), d.getNom(), d.getFaculte().getId(), d.getStatut(),
					d.getVersion());
		}
	}

	// ---------- Filière ----------
	public record FiliereCreation(@NotNull UUID departementId, @NotBlank @Size(max = 30) String code,
			@NotBlank @Size(max = 150) String intitule, @NotBlank @Size(max = 30) String niveau) {
	}

	public record FiliereModification(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String intitule,
			@NotBlank @Size(max = 30) String niveau) {
	}

	public record FiliereReponse(UUID id, String code, String intitule, String niveau, UUID departementId,
			UUID faculteId, Statut statut, long version) {
		public static FiliereReponse de(Filiere f) {
			return new FiliereReponse(f.getId(), f.getCode(), f.getIntitule(), f.getNiveau(), f.getDepartement().getId(),
					f.getDepartement().getFaculte().getId(), f.getStatut(), f.getVersion());
		}
	}

	// ---------- Semestre ----------
	public record SemestreCreation(@NotNull UUID filiereId, @NotNull @Min(1) @Max(12) Integer numero,
			@NotBlank @Size(max = 150) String intitule) {
	}

	public record SemestreModification(@NotNull @Min(1) @Max(12) Integer numero,
			@NotBlank @Size(max = 150) String intitule) {
	}

	public record SemestreReponse(UUID id, int numero, String intitule, UUID filiereId, UUID faculteId, Statut statut,
			long version) {
		public static SemestreReponse de(Semestre s) {
			return new SemestreReponse(s.getId(), s.getNumero(), s.getIntitule(), s.getFiliere().getId(),
					s.getFiliere().getDepartement().getFaculte().getId(), s.getStatut(), s.getVersion());
		}
	}

	// ---------- Module ----------
	public record ModuleCreation(@NotNull UUID semestreId, @NotBlank @Size(max = 30) String code,
			@NotBlank @Size(max = 150) String intitule, @NotNull @Positive Integer credits,
			@NotNull @PositiveOrZero Integer volumeCours, @NotNull @PositiveOrZero Integer volumeTD,
			@NotNull @PositiveOrZero Integer volumeTP) {
	}

	public record ModuleModification(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String intitule,
			@NotNull @Positive Integer credits, @NotNull @PositiveOrZero Integer volumeCours,
			@NotNull @PositiveOrZero Integer volumeTD, @NotNull @PositiveOrZero Integer volumeTP) {
	}

	/** Contient aussi filiereId et faculteId : enseignement-service en a besoin pour contrôler le périmètre. */
	public record ModuleReponse(UUID id, String code, String intitule, int credits, int volumeCours, int volumeTD,
			int volumeTP, UUID semestreId, UUID filiereId, UUID faculteId, Statut statut, long version) {
		public static ModuleReponse de(ModuleAcademique m) {
			Filiere f = m.getSemestre().getFiliere();
			return new ModuleReponse(m.getId(), m.getCode(), m.getIntitule(), m.getCredits(), m.getVolumeCours(),
					m.getVolumeTd(), m.getVolumeTp(), m.getSemestre().getId(), f.getId(),
					f.getDepartement().getFaculte().getId(), m.getStatut(), m.getVersion());
		}
	}

	// ---------- Arborescence ----------
	public record Noeud(UUID id, String type, String code, String libelle, Statut statut, List<Noeud> enfants) {
	}
}

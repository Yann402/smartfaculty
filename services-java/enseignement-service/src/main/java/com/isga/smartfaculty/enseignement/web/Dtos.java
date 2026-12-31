package com.isga.smartfaculty.enseignement.web;

import java.time.Instant;
import java.util.UUID;

import com.isga.smartfaculty.enseignement.domaine.Enseignement;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.domaine.TypeEnseignement;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Contrats REST : strictement identiques en V1 (Feign) et en V2 (Kafka). */
public final class Dtos {

	private Dtos() {
	}

	public record EnseignementRequete(@NotNull UUID moduleId, @NotNull UUID professeurId,
			@NotNull String anneeUniversitaire, @NotNull TypeEnseignement type, @Size(max = 30) String groupe,
			@NotNull @Positive Integer volumeHoraire) {
	}

	public record EnseignementReponse(UUID id, UUID moduleId, UUID professeurId, UUID semestreId, UUID filiereId,
			UUID faculteId, String anneeUniversitaire, TypeEnseignement type, String groupe, int volumeHoraire,
			StatutEnseignement statut, String motifReexamen, Instant creeLe, Instant modifieLe, long version) {
		public static EnseignementReponse de(Enseignement e) {
			return new EnseignementReponse(e.getId(), e.getModuleId(), e.getProfesseurId(), e.getSemestreId(),
					e.getFiliereId(), e.getFaculteId(), e.getAnneeUniversitaire(), e.getType(), e.getGroupe(),
					e.getVolumeHoraire(), e.getStatut(), e.getMotifReexamen(), e.getCreeLe(), e.getModifieLe(), e.getVersion());
		}
	}

	public record ChargeReponse(UUID professeurId, String anneeUniversitaire, long cours, long td, long tp, long total) {
	}
}

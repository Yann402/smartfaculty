package com.isga.smartfaculty.enseignement.domaine;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que ce service a besoin de savoir d'un professeur, quelle que soit la source (Feign ou projection Kafka). */
public record ProfesseurReference(UUID id, boolean actif, List<Rattachement> rattachements) {

	public record Rattachement(UUID faculteId, LocalDate dateDebut, LocalDate dateFin) {

		boolean couvre(AnneeUniversitaire annee) {
			return !dateDebut.isAfter(annee.fin()) && (dateFin == null || !dateFin.isBefore(annee.debut()));
		}
	}

	/** Le professeur est habilité s'il est rattaché à la faculté du module pendant l'année visée. */
	public boolean habilitePour(UUID faculteId, AnneeUniversitaire annee) {
		return rattachements.stream().anyMatch(r -> r.faculteId().equals(faculteId) && r.couvre(annee));
	}
}

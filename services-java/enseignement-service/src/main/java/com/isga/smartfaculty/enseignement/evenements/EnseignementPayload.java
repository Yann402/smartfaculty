package com.isga.smartfaculty.enseignement.evenements;

import java.util.UUID;

import com.isga.smartfaculty.enseignement.domaine.Enseignement;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.domaine.TypeEnseignement;

/** Le service pédagogique en déduira quel enseignant a des droits sur quel module. */
public record EnseignementPayload(UUID moduleId, UUID professeurId, UUID filiereId, UUID faculteId,
		String anneeUniversitaire, TypeEnseignement type, String groupe, int volumeHoraire, StatutEnseignement statut) {

	public static EnseignementPayload de(Enseignement e) {
		return new EnseignementPayload(e.getModuleId(), e.getProfesseurId(), e.getFiliereId(), e.getFaculteId(),
				e.getAnneeUniversitaire(), e.getType(), e.getGroupe(), e.getVolumeHoraire(), e.getStatut());
	}

	public static String type(Enseignement e) {
		return e.getStatut() == StatutEnseignement.ANNULEE ? "EnseignementCancelled" : "EnseignementUpdated";
	}
}

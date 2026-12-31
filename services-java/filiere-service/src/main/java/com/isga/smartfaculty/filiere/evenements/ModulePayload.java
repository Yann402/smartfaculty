package com.isga.smartfaculty.filiere.evenements;

import java.util.UUID;

import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;
import com.isga.smartfaculty.filiere.domaine.Statut;

public record ModulePayload(String code, String intitule, UUID semestreId, UUID filiereId, UUID faculteId, int credits,
		int volumeCours, int volumeTD, int volumeTP, Statut statut) {

	public static ModulePayload de(ModuleAcademique m) {
		Filiere f = m.getSemestre().getFiliere();
		return new ModulePayload(m.getCode(), m.getIntitule(), m.getSemestre().getId(), f.getId(),
				f.getDepartement().getFaculte().getId(), m.getCredits(), m.getVolumeCours(), m.getVolumeTd(),
				m.getVolumeTp(), m.getStatut());
	}

	/** Hors création, le type dépend de l'état : un module archivé s'annonce toujours comme tel. */
	public static String type(ModuleAcademique m) {
		return m.estActif() ? "ModuleUpdated" : "ModuleArchived";
	}
}

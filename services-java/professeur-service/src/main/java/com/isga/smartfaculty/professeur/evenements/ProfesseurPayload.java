package com.isga.smartfaculty.professeur.evenements;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.isga.smartfaculty.professeur.domaine.Professeur;
import com.isga.smartfaculty.professeur.domaine.StatutProfesseur;

/** Minimisation : ni email, ni matricule, ni grade, car aucun consommateur n'en a besoin. */
public record ProfesseurPayload(String nomAffiche, StatutProfesseur statut, List<AffiliationPayload> affiliations) {

	public record AffiliationPayload(UUID faculteId, LocalDate dateDebut, LocalDate dateFin) {
	}

	public static ProfesseurPayload de(Professeur p) {
		return new ProfesseurPayload(p.getPrenom() + " " + p.getNom(), p.getStatut(), p.getAffiliations().stream()
				.map(a -> new AffiliationPayload(a.getFaculteId(), a.getDateDebut(), a.getDateFin())).toList());
	}

	public static String type(Professeur p) {
		return p.getStatut() == StatutProfesseur.ACTIF ? "ProfesseurUpdated" : "ProfesseurDeactivated";
	}
}

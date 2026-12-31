package com.isga.smartfaculty.enseignement.projections;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.enseignement.commun.MetierException;
import com.isga.smartfaculty.enseignement.domaine.ModuleReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference;
import com.isga.smartfaculty.enseignement.domaine.ReferentielPort;

/** V2 : répond avec les copies locales. Aucun appel réseau vers les autres services. */
@Component
@Profile("kafka")
public class ReferentielProjections implements ReferentielPort {

	private final Projections projections;
	private final Synchronisation synchronisation;

	public ReferentielProjections(Projections projections, Synchronisation synchronisation) {
		this.projections = projections;
		this.synchronisation = synchronisation;
	}

	@Override
	public ModuleReference module(UUID id) {
		return projections.module(id).orElseGet(() -> {
			synchronisation.exigerAJour(Source.MODULES);
			// Relecture : l'événement a pu arriver pendant la vérification
			return projections.module(id).orElseThrow(
					() -> MetierException.introuvable("MODULE_INTROUVABLE", "Module introuvable : " + id));
		});
	}

	@Override
	public ProfesseurReference professeur(UUID id) {
		return projections.professeur(id).orElseGet(() -> {
			synchronisation.exigerAJour(Source.PROFESSEURS);
			return projections.professeur(id).orElseThrow(
					() -> MetierException.introuvable("PROFESSEUR_INTROUVABLE", "Professeur introuvable : " + id));
		});
	}
}

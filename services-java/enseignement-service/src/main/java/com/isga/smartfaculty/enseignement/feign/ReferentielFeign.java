package com.isga.smartfaculty.enseignement.feign;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.enseignement.domaine.ModuleReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference.Rattachement;
import com.isga.smartfaculty.enseignement.domaine.ReferentielPort;

/** V1 : interroge les services propriétaires au moment de la demande. */
@Component
@Profile("!kafka")
public class ReferentielFeign implements ReferentielPort {

	private static final String ACTIF = "ACTIF";

	private final ModuleClient modules;
	private final ProfesseurClient professeurs;
	private final AppelProtege appels;

	public ReferentielFeign(ModuleClient modules, ProfesseurClient professeurs, AppelProtege appels) {
		this.appels = appels;
		this.modules = modules;
		this.professeurs = professeurs;
	}

	@Override
	public ModuleReference module(UUID id) {
		var m = appels.executer("filiere-service", () -> modules.findById(id), "MODULE_INTROUVABLE", "Module introuvable : " + id);
		return new ModuleReference(m.id(), m.semestreId(), m.filiereId(), m.faculteId(), ACTIF.equals(m.statut()));
	}

	@Override
	public ProfesseurReference professeur(UUID id) {
		var p = appels.executer("professeur-service", () -> professeurs.findById(id), "PROFESSEUR_INTROUVABLE",
				"Professeur introuvable : " + id);
		List<Rattachement> rattachements = p.affiliations().stream()
				.map(a -> new Rattachement(a.faculteId(), a.dateDebut(), a.dateFin())).toList();
		return new ProfesseurReference(p.id(), ACTIF.equals(p.statut()), rattachements);
	}
}

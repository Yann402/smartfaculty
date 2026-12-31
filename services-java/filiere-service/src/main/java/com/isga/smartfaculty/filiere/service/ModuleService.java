package com.isga.smartfaculty.filiere.service;

import static com.isga.smartfaculty.filiere.depot.Filtres.contient;
import static com.isga.smartfaculty.filiere.depot.Filtres.egal;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.filiere.commun.MetierException;
import com.isga.smartfaculty.filiere.commun.PageReponse;
import com.isga.smartfaculty.filiere.depot.ModuleAcademiqueRepository;
import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;
import com.isga.smartfaculty.filiere.domaine.Semestre;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.evenements.KafkaConfig;
import com.isga.smartfaculty.filiere.evenements.ModulePayload;
import com.isga.smartfaculty.filiere.evenements.Publication;
import com.isga.smartfaculty.filiere.securite.Acces;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleCreation;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleModification;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleReponse;

@Service
@Transactional
public class ModuleService {

	private final ModuleAcademiqueRepository depot;
	private final SemestreService parents;
	private final Acces acces;
	private final Publication publication;

	public ModuleService(ModuleAcademiqueRepository depot, SemestreService parents, Acces acces,
			Publication publication) {
		this.publication = publication;
		this.acces = acces;
		this.depot = depot;
		this.parents = parents;
	}

	@Transactional(readOnly = true)
	public PageReponse<ModuleReponse> lister(UUID faculteId, UUID filiereId, UUID semestreId, String q, Statut statut, Pageable page) {
		Specification<ModuleAcademique> filtre = Specification.allOf(egal("semestre.filiere.departement.faculte.id", faculteId),
				egal("semestre.filiere.id", filiereId), egal("semestre.id", semestreId), contient(q, "code", "intitule"), egal("statut", statut));
		return PageReponse.de(depot.findAll(filtre, page).map(ModuleReponse::de));
	}

	@Transactional(readOnly = true)
	public ModuleReponse consulter(UUID id) {
		return ModuleReponse.de(trouver(id));
	}

	public ModuleReponse creer(ModuleCreation r) {
		Semestre semestre = parents.trouver(r.semestreId());
		exigerGestion(semestre);
		ReglesReferentiel.exigerParentActif(semestre);
		ReglesReferentiel.refuserDoublon(depot.existsBySemestreIdAndCode(semestre.getId(), r.code()), r.code());
		return enregistrer("ModuleCreated", new ModuleAcademique(semestre, r.code(), r.intitule(), r.credits(), r.volumeCours(), r.volumeTD(), r.volumeTP()));
	}

	public ModuleReponse modifier(UUID id, ModuleModification r) {
		ModuleAcademique e = trouver(id);
		exigerGestion(e.getSemestre());
		ReglesReferentiel.refuserDoublon(depot.existsBySemestreIdAndCodeAndIdNot(e.getSemestre().getId(), r.code(), id), r.code());
		e.modifier(r.code(), r.intitule(), r.credits(), r.volumeCours(), r.volumeTD(), r.volumeTP());
		return enregistrer(null, e);
	}

	public ModuleReponse changerStatut(UUID id, Statut statut) {
		ModuleAcademique e = trouver(id);
		exigerGestion(e.getSemestre());
		ReglesReferentiel.changerStatut(e, statut, false);
		return enregistrer(null, e);
	}

	ModuleAcademique trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("MODULE_INTROUVABLE", "Module introuvable : " + id));
	}

	/** Enregistre le module et son événement dans la même transaction. */
	private ModuleReponse enregistrer(String type, ModuleAcademique module) {
		ModuleAcademique m = depot.saveAndFlush(module); // flush : la version envoyée est la version définitive
		publication.publier(KafkaConfig.TOPIC, type == null ? ModulePayload.type(m) : type, m.getId(), m.getVersion(),
				ModulePayload.de(m));
		return ModuleReponse.de(m);
	}

	private void exigerGestion(Semestre s) {
		Filiere f = s.getFiliere();
		acces.exiger(acces.gere(f.getDepartement().getFaculte().getId(), f.getId()));
	}
}

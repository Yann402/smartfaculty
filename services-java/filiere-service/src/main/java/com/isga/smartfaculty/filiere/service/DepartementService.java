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
import com.isga.smartfaculty.filiere.depot.DepartementRepository;
import com.isga.smartfaculty.filiere.depot.FiliereRepository;
import com.isga.smartfaculty.filiere.domaine.Departement;
import com.isga.smartfaculty.filiere.domaine.Faculte;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.securite.Acces;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementCreation;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementModification;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementReponse;

@Service
@Transactional
public class DepartementService {

	private final DepartementRepository depot;
	private final FiliereRepository enfants;
	private final FaculteService parents;
	private final Acces acces;

	public DepartementService(DepartementRepository depot, FiliereRepository enfants, FaculteService parents, Acces acces) {
		this.acces = acces;
		this.depot = depot;
		this.enfants = enfants;
		this.parents = parents;
	}

	@Transactional(readOnly = true)
	public PageReponse<DepartementReponse> lister(UUID faculteId, String q, Statut statut, Pageable page) {
		Specification<Departement> filtre = Specification.allOf(egal("faculte.id", faculteId), contient(q, "code", "nom"), egal("statut", statut));
		return PageReponse.de(depot.findAll(filtre, page).map(DepartementReponse::de));
	}

	@Transactional(readOnly = true)
	public DepartementReponse consulter(UUID id) {
		return DepartementReponse.de(trouver(id));
	}

	public DepartementReponse creer(DepartementCreation r) {
		acces.exiger(acces.administre(r.faculteId()));
		Faculte faculte = parents.trouver(r.faculteId());
		ReglesReferentiel.exigerParentActif(faculte);
		ReglesReferentiel.refuserDoublon(depot.existsByFaculteIdAndCode(faculte.getId(), r.code()), r.code());
		return DepartementReponse.de(depot.saveAndFlush(new Departement(faculte, r.code(), r.nom())));
	}

	public DepartementReponse modifier(UUID id, DepartementModification r) {
		Departement e = trouver(id);
		acces.exiger(acces.administre(e.getFaculte().getId()));
		ReglesReferentiel.refuserDoublon(depot.existsByFaculteIdAndCodeAndIdNot(e.getFaculte().getId(), r.code(), id), r.code());
		e.modifier(r.code(), r.nom());
		return DepartementReponse.de(depot.saveAndFlush(e));
	}

	public DepartementReponse changerStatut(UUID id, Statut statut) {
		Departement e = trouver(id);
		acces.exiger(acces.administre(e.getFaculte().getId()));
		ReglesReferentiel.changerStatut(e, statut, enfants.existsByDepartementIdAndStatut(id, Statut.ACTIF));
		return DepartementReponse.de(depot.saveAndFlush(e));
	}

	Departement trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("DEPARTEMENT_INTROUVABLE", "Département introuvable : " + id));
	}
}

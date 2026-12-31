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
import com.isga.smartfaculty.filiere.depot.FaculteRepository;
import com.isga.smartfaculty.filiere.domaine.Faculte;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.securite.Acces;
import com.isga.smartfaculty.filiere.web.Dtos.FaculteReponse;
import com.isga.smartfaculty.filiere.web.Dtos.FaculteRequete;

@Service
@Transactional
public class FaculteService {

	private final FaculteRepository depot;
	private final DepartementRepository enfants;
	private final Acces acces;

	public FaculteService(FaculteRepository depot, DepartementRepository enfants, Acces acces) {
		this.acces = acces;
		this.depot = depot;
		this.enfants = enfants;
	}

	@Transactional(readOnly = true)
	public PageReponse<FaculteReponse> lister(String q, Statut statut, Pageable page) {
		Specification<Faculte> filtre = Specification.allOf(contient(q, "code", "nom", "ville"), egal("statut", statut));
		return PageReponse.de(depot.findAll(filtre, page).map(FaculteReponse::de));
	}

	@Transactional(readOnly = true)
	public FaculteReponse consulter(UUID id) {
		return FaculteReponse.de(trouver(id));
	}

	public FaculteReponse creer(FaculteRequete r) {
		acces.exigerAdminGlobal();
		ReglesReferentiel.refuserDoublon(depot.existsByCode(r.code()), r.code());
		return FaculteReponse.de(depot.saveAndFlush(new Faculte(r.code(), r.nom(), r.ville())));
	}

	public FaculteReponse modifier(UUID id, FaculteRequete r) {
		Faculte e = trouver(id);
		acces.exigerAdminGlobal();
		ReglesReferentiel.refuserDoublon(depot.existsByCodeAndIdNot(r.code(), id), r.code());
		e.modifier(r.code(), r.nom(), r.ville());
		return FaculteReponse.de(depot.saveAndFlush(e));
	}

	public FaculteReponse changerStatut(UUID id, Statut statut) {
		Faculte e = trouver(id);
		acces.exigerAdminGlobal();
		ReglesReferentiel.changerStatut(e, statut, enfants.existsByFaculteIdAndStatut(id, Statut.ACTIF));
		return FaculteReponse.de(depot.saveAndFlush(e));
	}

	Faculte trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("FACULTE_INTROUVABLE", "Faculté introuvable : " + id));
	}
}

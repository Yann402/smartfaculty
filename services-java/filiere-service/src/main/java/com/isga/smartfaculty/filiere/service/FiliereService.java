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
import com.isga.smartfaculty.filiere.depot.FiliereRepository;
import com.isga.smartfaculty.filiere.depot.SemestreRepository;
import com.isga.smartfaculty.filiere.domaine.Departement;
import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.securite.Acces;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereCreation;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereModification;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereReponse;

@Service
@Transactional
public class FiliereService {

	private final FiliereRepository depot;
	private final SemestreRepository enfants;
	private final DepartementService parents;
	private final Acces acces;

	public FiliereService(FiliereRepository depot, SemestreRepository enfants, DepartementService parents, Acces acces) {
		this.acces = acces;
		this.depot = depot;
		this.enfants = enfants;
		this.parents = parents;
	}

	@Transactional(readOnly = true)
	public PageReponse<FiliereReponse> lister(UUID faculteId, UUID departementId, String niveau, String q, Statut statut, Pageable page) {
		Specification<Filiere> filtre = Specification.allOf(egal("departement.faculte.id", faculteId),
				egal("departement.id", departementId), egal("niveau", niveau), contient(q, "code", "intitule"), egal("statut", statut));
		return PageReponse.de(depot.findAll(filtre, page).map(FiliereReponse::de));
	}

	@Transactional(readOnly = true)
	public FiliereReponse consulter(UUID id) {
		return FiliereReponse.de(trouver(id));
	}

	public FiliereReponse creer(FiliereCreation r) {
		Departement departement = parents.trouver(r.departementId());
		acces.exiger(acces.administre(departement.getFaculte().getId()));
		ReglesReferentiel.exigerParentActif(departement);
		ReglesReferentiel.refuserDoublon(depot.existsByDepartementIdAndCode(departement.getId(), r.code()), r.code());
		return FiliereReponse.de(depot.saveAndFlush(new Filiere(departement, r.code(), r.intitule(), r.niveau())));
	}

	public FiliereReponse modifier(UUID id, FiliereModification r) {
		Filiere e = trouver(id);
		acces.exiger(acces.administre(e.getDepartement().getFaculte().getId()));
		ReglesReferentiel.refuserDoublon(depot.existsByDepartementIdAndCodeAndIdNot(e.getDepartement().getId(), r.code(), id), r.code());
		e.modifier(r.code(), r.intitule(), r.niveau());
		return FiliereReponse.de(depot.saveAndFlush(e));
	}

	public FiliereReponse changerStatut(UUID id, Statut statut) {
		Filiere e = trouver(id);
		acces.exiger(acces.administre(e.getDepartement().getFaculte().getId()));
		ReglesReferentiel.changerStatut(e, statut, enfants.existsByFiliereIdAndStatut(id, Statut.ACTIF));
		return FiliereReponse.de(depot.saveAndFlush(e));
	}

	Filiere trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("FILIERE_INTROUVABLE", "Filière introuvable : " + id));
	}
}

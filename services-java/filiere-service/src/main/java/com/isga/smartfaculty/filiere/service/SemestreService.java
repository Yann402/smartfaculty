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
import com.isga.smartfaculty.filiere.depot.SemestreRepository;
import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.Semestre;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.securite.Acces;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreCreation;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreModification;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreReponse;

@Service
@Transactional
public class SemestreService {

	private final SemestreRepository depot;
	private final ModuleAcademiqueRepository enfants;
	private final FiliereService parents;
	private final Acces acces;

	public SemestreService(SemestreRepository depot, ModuleAcademiqueRepository enfants, FiliereService parents, Acces acces) {
		this.acces = acces;
		this.depot = depot;
		this.enfants = enfants;
		this.parents = parents;
	}

	@Transactional(readOnly = true)
	public PageReponse<SemestreReponse> lister(UUID filiereId, String q, Statut statut, Pageable page) {
		Specification<Semestre> filtre = Specification.allOf(egal("filiere.id", filiereId), contient(q, "intitule"), egal("statut", statut));
		return PageReponse.de(depot.findAll(filtre, page).map(SemestreReponse::de));
	}

	@Transactional(readOnly = true)
	public SemestreReponse consulter(UUID id) {
		return SemestreReponse.de(trouver(id));
	}

	public SemestreReponse creer(SemestreCreation r) {
		Filiere filiere = parents.trouver(r.filiereId());
		exigerGestion(filiere);
		ReglesReferentiel.exigerParentActif(filiere);
		ReglesReferentiel.refuserDoublon(depot.existsByFiliereIdAndNumero(filiere.getId(), r.numero()), "S" + r.numero());
		return SemestreReponse.de(depot.saveAndFlush(new Semestre(filiere, r.numero(), r.intitule())));
	}

	public SemestreReponse modifier(UUID id, SemestreModification r) {
		Semestre e = trouver(id);
		exigerGestion(e.getFiliere());
		ReglesReferentiel.refuserDoublon(depot.existsByFiliereIdAndNumeroAndIdNot(e.getFiliere().getId(), r.numero(), id), "S" + r.numero());
		e.modifier(r.numero(), r.intitule());
		return SemestreReponse.de(depot.saveAndFlush(e));
	}

	public SemestreReponse changerStatut(UUID id, Statut statut) {
		Semestre e = trouver(id);
		exigerGestion(e.getFiliere());
		ReglesReferentiel.changerStatut(e, statut, enfants.existsBySemestreIdAndStatut(id, Statut.ACTIF));
		return SemestreReponse.de(depot.saveAndFlush(e));
	}

	Semestre trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("SEMESTRE_INTROUVABLE", "Semestre introuvable : " + id));
	}

	private void exigerGestion(Filiere f) {
		acces.exiger(acces.gere(f.getDepartement().getFaculte().getId(), f.getId()));
	}
}

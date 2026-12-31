package com.isga.smartfaculty.enseignement.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.isga.smartfaculty.enseignement.commun.MetierException;
import com.isga.smartfaculty.enseignement.commun.PageReponse;
import com.isga.smartfaculty.enseignement.depot.EnseignementRepository;
import com.isga.smartfaculty.enseignement.domaine.AnneeUniversitaire;
import com.isga.smartfaculty.enseignement.domaine.Enseignement;
import com.isga.smartfaculty.enseignement.domaine.ModuleReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference;
import com.isga.smartfaculty.enseignement.domaine.ReferentielPort;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.domaine.TypeEnseignement;
import com.isga.smartfaculty.enseignement.evenements.EnseignementPayload;
import com.isga.smartfaculty.enseignement.evenements.KafkaConfig;
import com.isga.smartfaculty.enseignement.evenements.Publication;
import com.isga.smartfaculty.enseignement.securite.Acces;
import com.isga.smartfaculty.enseignement.web.Dtos.ChargeReponse;
import com.isga.smartfaculty.enseignement.web.Dtos.EnseignementReponse;
import com.isga.smartfaculty.enseignement.web.Dtos.EnseignementRequete;

import jakarta.persistence.criteria.Predicate;

/**
 * Pas de @Transactional sur la classe : les vérifications distantes se font AVANT d'ouvrir la transaction,
 * pour ne pas immobiliser une connexion à la base pendant un appel réseau.
 */
@Service
public class EnseignementService {

	private static final UUID AUCUN = new UUID(0, 0);

	private final EnseignementRepository depot;
	private final ReferentielPort referentiel;
	private final TransactionTemplate transaction;
	private final Acces acces;
	private final Publication publication;

	public EnseignementService(EnseignementRepository depot, ReferentielPort referentiel, TransactionTemplate transaction,
			Acces acces, Publication publication) {
		this.publication = publication;
		this.acces = acces;
		this.depot = depot;
		this.referentiel = referentiel;
		this.transaction = transaction;
	}

	public EnseignementReponse creer(EnseignementRequete r) {
		AnneeUniversitaire annee = new AnneeUniversitaire(r.anneeUniversitaire());
		ModuleReference module = moduleGere(r.moduleId());
		ProfesseurReference professeur = referentiel.professeur(r.professeurId());
		return transaction.execute(t -> {
			String groupe = normaliser(r.groupe());
			Enseignement e = Enseignement.affecter(module, professeur, annee, r.type(), groupe, r.volumeHoraire());
			refuserDoublon(e, AUCUN);
			return enregistrer("EnseignementCreated", e);
		});
	}

	public EnseignementReponse modifier(UUID id, EnseignementRequete r) {
		AnneeUniversitaire annee = new AnneeUniversitaire(r.anneeUniversitaire());
		exigerGestion(trouver(id)); // droits sur l'affectation actuelle, puis sur le module demandé
		ModuleReference module = moduleGere(r.moduleId());
		ProfesseurReference professeur = referentiel.professeur(r.professeurId());
		return transaction.execute(t -> {
			// Doublon contrôlé avant de modifier l'entité, sinon Hibernate l'enregistrerait avant la requête
			String groupe = normaliser(r.groupe());
			refuserDoublon(module.id(), professeur.id(), annee.valeur(), r.type(), groupe, id);
			Enseignement e = trouver(id);
			e.modifier(module, professeur, annee, r.type(), groupe, r.volumeHoraire());
			return enregistrer(null, e);
		});
	}

	/** Annuler deux fois donne le même résultat : l'opération est idempotente. */
	public EnseignementReponse annuler(UUID id) {
		return transaction.execute(t -> {
			Enseignement e = trouver(id);
			exigerGestion(e);
			e.annuler();
			return enregistrer(null, e);
		});
	}

	public EnseignementReponse consulter(UUID id) {
		Enseignement e = trouver(id);
		acces.exiger(acces.gere(e.getFaculteId(), e.getFiliereId()) || e.getProfesseurId().equals(acces.professeurId()));
		return EnseignementReponse.de(e);
	}

	public PageReponse<EnseignementReponse> rechercher(Criteres c, Pageable page) {
		return PageReponse.de(depot.findAll(c.versSpecification().and(visibles()), page).map(EnseignementReponse::de));
	}

	public ChargeReponse charge(UUID professeurId, String annee) {
		String valeur = new AnneeUniversitaire(annee).valeur();
		boolean encadrant = acces.a("ADMIN_FACULTE") || acces.a("COORDINATEUR");
		acces.exiger(acces.estAdminGlobal() || professeurId.equals(acces.professeurId()) || encadrant);
		// Un encadrant n'obtient que les heures effectuées dans ses facultés
		boolean toutes = acces.estAdminGlobal() || professeurId.equals(acces.professeurId());
		Set<UUID> facultes = toutes || acces.facultes().isEmpty() ? Set.of(AUCUN) : acces.facultes();
		long cours = 0;
		long td = 0;
		long tp = 0;
		for (var t : depot.totaux(professeurId, valeur, toutes, facultes)) {
			switch (t.getType()) {
			case COURS -> cours = t.getHeures();
			case TD -> td = t.getHeures();
			case TP -> tp = t.getHeures();
			}
		}
		return new ChargeReponse(professeurId, valeur, cours, td, tp, cours + td + tp);
	}

	/** Enregistre l'affectation et son événement dans la même transaction. */
	private EnseignementReponse enregistrer(String type, Enseignement enseignement) {
		Enseignement e = depot.saveAndFlush(enseignement); // flush : la version envoyée est la version définitive
		publication.publier(KafkaConfig.TOPIC, type == null ? EnseignementPayload.type(e) : type, e.getId(),
				e.getVersion(), EnseignementPayload.de(e));
		return EnseignementReponse.de(e);
	}

	private ModuleReference moduleGere(UUID moduleId) {
		ModuleReference module = referentiel.module(moduleId);
		acces.exiger(acces.gere(module.faculteId(), module.filiereId()));
		return module;
	}

	private void exigerGestion(Enseignement e) {
		acces.exiger(acces.gere(e.getFaculteId(), e.getFiliereId()));
	}

	/** Filtre ajouté à toute recherche : périmètre de l'encadrant, ou affectations de l'enseignant lui-même. */
	private Specification<Enseignement> visibles() {
		if (acces.estAdminGlobal()) {
			return Specification.unrestricted();
		}
		acces.exiger(acces.a("ADMIN_FACULTE") || acces.a("COORDINATEUR") || acces.a("ENSEIGNANT"));
		return (e, requete, cb) -> {
			List<Predicate> ou = new ArrayList<>();
			if (acces.a("ADMIN_FACULTE") && !acces.facultes().isEmpty()) {
				ou.add(e.get("faculteId").in(acces.facultes()));
			}
			if (acces.a("COORDINATEUR") && !acces.filieres().isEmpty()) {
				ou.add(e.get("filiereId").in(acces.filieres()));
			}
			if (acces.professeurId() != null) {
				ou.add(cb.equal(e.get("professeurId"), acces.professeurId()));
			}
			return cb.or(ou.toArray(Predicate[]::new)); // liste vide = faux : rien n'est visible
		};
	}

	private Enseignement trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("ENSEIGNEMENT_INTROUVABLE", "Enseignement introuvable : " + id));
	}

	private void refuserDoublon(Enseignement e, UUID sauf) {
		refuserDoublon(e.getModuleId(), e.getProfesseurId(), e.getAnneeUniversitaire(), e.getType(), e.getGroupe(), sauf);
	}

	private void refuserDoublon(UUID module, UUID professeur, String annee, TypeEnseignement type, String groupe,
			UUID sauf) {
		if (depot.doublonExiste(module, professeur, annee, type, groupe == null ? "" : groupe, sauf)) {
			throw MetierException.conflit("DOUBLON",
					"Ce professeur a déjà cette affectation (module, année, type et groupe identiques).");
		}
	}

	private static String normaliser(String groupe) {
		return groupe == null || groupe.isBlank() ? null : groupe.trim();
	}

	/** Critères de recherche : ceux laissés à null sont ignorés. */
	public record Criteres(UUID professeurId, UUID moduleId, UUID faculteId, UUID filiereId, UUID semestreId,
			TypeEnseignement type, String annee, StatutEnseignement statut) {

		Specification<Enseignement> versSpecification() {
			return (e, requete, cb) -> {
				List<Predicate> et = new ArrayList<>();
				String[] champs = { "professeurId", "moduleId", "faculteId", "filiereId", "semestreId", "type",
						"anneeUniversitaire", "statut" };
				Object[] valeurs = { professeurId, moduleId, faculteId, filiereId, semestreId, type, annee, statut };
				for (int i = 0; i < champs.length; i++) {
					if (valeurs[i] != null) {
						et.add(cb.equal(e.get(champs[i]), valeurs[i]));
					}
				}
				return cb.and(et.toArray(Predicate[]::new));
			};
		}
	}
}

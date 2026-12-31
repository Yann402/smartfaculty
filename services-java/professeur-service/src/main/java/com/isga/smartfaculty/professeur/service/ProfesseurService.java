package com.isga.smartfaculty.professeur.service;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.professeur.commun.MetierException;
import com.isga.smartfaculty.professeur.commun.PageReponse;
import com.isga.smartfaculty.professeur.depot.CriteresProfesseur;
import com.isga.smartfaculty.professeur.depot.GradeRepository;
import com.isga.smartfaculty.professeur.depot.ProfesseurRepository;
import com.isga.smartfaculty.professeur.depot.SpecialiteRepository;
import com.isga.smartfaculty.professeur.domaine.Grade;
import com.isga.smartfaculty.professeur.domaine.Professeur;
import com.isga.smartfaculty.professeur.domaine.Specialite;
import com.isga.smartfaculty.professeur.domaine.StatutProfesseur;
import com.isga.smartfaculty.professeur.evenements.KafkaConfig;
import com.isga.smartfaculty.professeur.evenements.ProfesseurPayload;
import com.isga.smartfaculty.professeur.evenements.Publication;
import com.isga.smartfaculty.professeur.securite.Acces;
import com.isga.smartfaculty.professeur.web.Dtos.AffiliationRequete;
import com.isga.smartfaculty.professeur.web.Dtos.ClotureRequete;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurCreation;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurModification;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurReponse;

@Service
@Transactional
public class ProfesseurService {

	private final ProfesseurRepository depot;
	private final GradeRepository grades;
	private final SpecialiteRepository specialites;
	private final Acces acces;
	private final Publication publication;

	public ProfesseurService(ProfesseurRepository depot, GradeRepository grades, SpecialiteRepository specialites,
			Acces acces, Publication publication) {
		this.publication = publication;
		this.acces = acces;
		this.depot = depot;
		this.grades = grades;
		this.specialites = specialites;
	}

	@Transactional(readOnly = true)
	public PageReponse<ProfesseurReponse> rechercher(CriteresProfesseur criteres, Pageable page) {
		return PageReponse.de(depot.findAll(criteres.versSpecification().and(visibles()), page).map(ProfesseurReponse::de));
	}

	@Transactional(readOnly = true)
	public ProfesseurReponse consulter(UUID id) {
		Professeur p = trouver(id);
		boolean encadrant = (acces.a("ADMIN_FACULTE") || acces.a("COORDINATEUR")) && affilieA(p, acces.facultes());
		acces.exiger(acces.estAdminGlobal() || encadrant || id.equals(acces.professeurId()));
		return ProfesseurReponse.de(p);
	}

	public ProfesseurReponse creer(ProfesseurCreation r) {
		boolean dansSonPerimetre = r.affiliations() != null && !r.affiliations().isEmpty()
				&& r.affiliations().stream().allMatch(a -> acces.administre(a.faculteId()));
		acces.exiger(acces.estAdminGlobal() || dansSonPerimetre);
		String email = normaliser(r.emailProfessionnel());
		if (depot.existsByMatricule(r.matricule())) {
			throw MetierException.conflit("DOUBLON", "Matricule déjà utilisé : " + r.matricule());
		}
		if (depot.existsByEmailProfessionnel(email)) {
			throw MetierException.conflit("DOUBLON", "Email professionnel déjà utilisé.");
		}
		Professeur p = new Professeur(r.matricule());
		p.modifier(r.nom(), r.prenom(), email, grade(r.gradeId()), r.userId(), specialites(r.specialiteIds()));
		if (r.affiliations() != null) {
			r.affiliations().forEach(a -> affilier(p, a));
		}
		return enregistrer("ProfesseurCreated", p);
	}

	public ProfesseurReponse modifier(UUID id, ProfesseurModification r) {
		Professeur p = trouver(id);
		exigerGestion(p);
		String email = normaliser(r.emailProfessionnel());
		if (depot.existsByEmailProfessionnelAndIdNot(email, id)) {
			throw MetierException.conflit("DOUBLON", "Email professionnel déjà utilisé.");
		}
		p.modifier(r.nom(), r.prenom(), email, grade(r.gradeId()), r.userId(), specialites(r.specialiteIds()));
		return enregistrer(null, p);
	}

	public ProfesseurReponse changerStatut(UUID id, StatutProfesseur statut) {
		Professeur p = trouver(id);
		exigerGestion(p);
		p.setStatut(statut);
		return enregistrer(null, p);
	}

	public ProfesseurReponse ajouterAffiliation(UUID id, AffiliationRequete r) {
		acces.exiger(acces.administre(r.faculteId()));
		Professeur p = trouver(id);
		affilier(p, r);
		return enregistrer(null, p);
	}

	public ProfesseurReponse cloturerAffiliation(UUID id, UUID affiliationId, ClotureRequete r) {
		Professeur p = trouver(id);
		p.getAffiliations().stream().filter(a -> a.getId().equals(affiliationId)).findFirst()
				.ifPresent(a -> acces.exiger(acces.administre(a.getFaculteId())));
		p.cloturerAffiliation(affiliationId, r.dateFin());
		return enregistrer(null, p);
	}

	/** Enregistre le professeur et son événement dans la même transaction. */
	private ProfesseurReponse enregistrer(String type, Professeur professeur) {
		Professeur p = depot.saveAndFlush(professeur); // flush : la version envoyée est la version définitive
		publication.publier(KafkaConfig.TOPIC, type == null ? ProfesseurPayload.type(p) : type, p.getId(),
				p.getVersion(), ProfesseurPayload.de(p));
		return ProfesseurReponse.de(p);
	}

	/** Filtre ajouté à toute recherche : chacun ne voit que les professeurs de son périmètre. */
	private Specification<Professeur> visibles() {
		if (acces.estAdminGlobal()) {
			return Specification.unrestricted();
		}
		if (acces.a("ADMIN_FACULTE") || acces.a("COORDINATEUR")) {
			return CriteresProfesseur.affiliesA(acces.facultes());
		}
		acces.exiger(acces.a("ENSEIGNANT") && acces.professeurId() != null);
		UUID moi = acces.professeurId();
		return (p, requete, cb) -> cb.equal(p.get("id"), moi);
	}

	private void exigerGestion(Professeur p) {
		acces.exiger(acces.estAdminGlobal() || (acces.a("ADMIN_FACULTE") && affilieA(p, acces.facultes())));
	}

	private static boolean affilieA(Professeur p, Set<UUID> facultes) {
		return p.getAffiliations().stream().anyMatch(a -> facultes.contains(a.getFaculteId()));
	}

	private static void affilier(Professeur p, AffiliationRequete a) {
		p.affilier(a.faculteId(), a.departementId(), a.dateDebut(), a.dateFin());
	}

	private static String normaliser(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private Professeur trouver(UUID id) {
		return depot.findById(id).orElseThrow(
				() -> MetierException.introuvable("PROFESSEUR_INTROUVABLE", "Professeur introuvable : " + id));
	}

	private Grade grade(UUID id) {
		return grades.findById(id)
				.orElseThrow(() -> MetierException.introuvable("GRADE_INTROUVABLE", "Grade introuvable : " + id));
	}

	private Set<Specialite> specialites(Set<UUID> ids) {
		if (ids == null || ids.isEmpty()) {
			return Set.of();
		}
		List<Specialite> trouvees = specialites.findAllById(ids);
		if (trouvees.size() != ids.size()) {
			throw MetierException.introuvable("SPECIALITE_INTROUVABLE", "Au moins une spécialité est introuvable.");
		}
		return new HashSet<>(trouvees);
	}
}

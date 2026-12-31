package com.isga.smartfaculty.professeur.depot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import com.isga.smartfaculty.professeur.domaine.Affiliation;
import com.isga.smartfaculty.professeur.domaine.Professeur;
import com.isga.smartfaculty.professeur.domaine.StatutProfesseur;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Recherche multicritère : chaque critère laissé à null est ignoré. */
public record CriteresProfesseur(UUID faculteId, UUID departementId, String specialite, UUID gradeId,
		StatutProfesseur statut, String q) {

	public Specification<Professeur> versSpecification() {
		return (prof, requete, cb) -> {
			List<Predicate> et = new ArrayList<>();
			if (faculteId != null || departementId != null) {
				// "exists" plutôt qu'une jointure : pas de doublons, donc une pagination juste
				Subquery<Integer> sous = requete.subquery(Integer.class);
				Root<Affiliation> a = sous.from(Affiliation.class);
				LocalDate aujourdhui = LocalDate.now();
				List<Predicate> cond = new ArrayList<>();
				cond.add(cb.equal(a.get("professeur"), prof));
				cond.add(cb.lessThanOrEqualTo(a.get("dateDebut"), aujourdhui));
				cond.add(cb.or(cb.isNull(a.get("dateFin")), cb.greaterThanOrEqualTo(a.get("dateFin"), aujourdhui)));
				if (faculteId != null) {
					cond.add(cb.equal(a.get("faculteId"), faculteId));
				}
				if (departementId != null) {
					cond.add(cb.equal(a.get("departementId"), departementId));
				}
				et.add(cb.exists(sous.select(cb.literal(1)).where(cond.toArray(Predicate[]::new))));
			}
			if (specialite != null && !specialite.isBlank()) {
				Subquery<Integer> sous = requete.subquery(Integer.class);
				Root<Professeur> p = sous.correlate(prof);
				et.add(cb.exists(sous.select(cb.literal(1))
						.where(cb.like(cb.lower(p.join("specialites").get("libelle")), motif(specialite), '!'))));
			}
			if (gradeId != null) {
				et.add(cb.equal(prof.get("grade").get("id"), gradeId));
			}
			if (statut != null) {
				et.add(cb.equal(prof.get("statut"), statut));
			}
			if (q != null && !q.isBlank()) {
				et.add(cb.or(cb.like(cb.lower(prof.get("nom")), motif(q), '!'),
						cb.like(cb.lower(prof.get("prenom")), motif(q), '!'),
						cb.like(cb.lower(prof.get("matricule")), motif(q), '!')));
			}
			return cb.and(et.toArray(Predicate[]::new));
		};
	}

	/** Professeurs ayant (ou ayant eu) une affiliation à l'une de ces facultés. */
	public static Specification<Professeur> affiliesA(Set<UUID> facultes) {
		return (prof, requete, cb) -> {
			if (facultes.isEmpty()) {
				return cb.disjunction(); // périmètre vide : aucun résultat
			}
			Subquery<Integer> sous = requete.subquery(Integer.class);
			Root<Affiliation> a = sous.from(Affiliation.class);
			return cb.exists(sous.select(cb.literal(1))
					.where(cb.equal(a.get("professeur"), prof), a.get("faculteId").in(facultes)));
		};
	}

	private static String motif(String mot) {
		return "%" + mot.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}

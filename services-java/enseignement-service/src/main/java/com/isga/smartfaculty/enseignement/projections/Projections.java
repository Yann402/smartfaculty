package com.isga.smartfaculty.enseignement.projections;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.isga.smartfaculty.enseignement.domaine.ModuleReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference.Rattachement;
import com.isga.smartfaculty.enseignement.evenements.Evenement;

import tools.jackson.databind.json.JsonMapper;

/** Accès SQL aux copies locales. La clause "where version <" rend chaque mise à jour monotone. */
@Repository
@Profile("kafka")
public class Projections {

	public record ModulePayload(String code, String intitule, UUID semestreId, UUID filiereId, UUID faculteId,
			String statut) {
	}

	public record ProfesseurPayload(String nomAffiche, String statut, List<AffiliationPayload> affiliations) {
	}

	public record AffiliationPayload(UUID faculteId, LocalDate dateDebut, LocalDate dateFin) {
	}

	private final JdbcClient jdbc;
	private final JsonMapper json;

	Projections(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	/** Vrai si l'événement est nouveau. L'insertion fait partie de la même transaction que son effet. */
	boolean enregistrerReception(UUID eventId) {
		return jdbc.sql("insert into evenement_traite (event_id) values (?) on conflict do nothing").param(eventId)
				.update() == 1;
	}

	boolean appliquerModule(Evenement<ModulePayload> e) {
		ModulePayload m = e.payload();
		return jdbc.sql("""
				insert into projection_module as p
				  (module_id, code, intitule, semestre_id, filiere_id, faculte_id, statut, version, updated_at)
				values (?, ?, ?, ?, ?, ?, ?, ?, ?)
				on conflict (module_id) do update set code = excluded.code, intitule = excluded.intitule,
				  semestre_id = excluded.semestre_id, filiere_id = excluded.filiere_id, faculte_id = excluded.faculte_id,
				  statut = excluded.statut, version = excluded.version, updated_at = excluded.updated_at
				where p.version < excluded.version""")
				.params(e.aggregateId(), m.code(), m.intitule(), m.semestreId(), m.filiereId(), m.faculteId(), m.statut(),
						e.aggregateVersion(), Timestamp.from(e.occurredAt()))
				.update() == 1;
	}

	boolean appliquerProfesseur(Evenement<ProfesseurPayload> e) {
		ProfesseurPayload p = e.payload();
		return jdbc.sql("""
				insert into projection_professeur as p
				  (professeur_id, nom_affiche, affiliations, statut, version, updated_at)
				values (?, ?, ?, ?, ?, ?)
				on conflict (professeur_id) do update set nom_affiche = excluded.nom_affiche,
				  affiliations = excluded.affiliations, statut = excluded.statut, version = excluded.version,
				  updated_at = excluded.updated_at
				where p.version < excluded.version""")
				.params(e.aggregateId(), p.nomAffiche(), json.writeValueAsString(p.affiliations()), p.statut(),
						e.aggregateVersion(), Timestamp.from(e.occurredAt()))
				.update() == 1;
	}

	public Optional<ModuleReference> module(UUID id) {
		return jdbc.sql("select semestre_id, filiere_id, faculte_id, statut from projection_module where module_id = ?")
				.param(id).query((rs, i) -> new ModuleReference(id, rs.getObject(1, UUID.class),
						rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), "ACTIF".equals(rs.getString(4))))
				.optional();
	}

	public Optional<ProfesseurReference> professeur(UUID id) {
		return jdbc.sql("select affiliations, statut from projection_professeur where professeur_id = ?").param(id)
				.query((rs, i) -> new ProfesseurReference(id, "ACTIF".equals(rs.getString(2)),
						Arrays.stream(json.readValue(rs.getString(1), AffiliationPayload[].class))
								.map(a -> new Rattachement(a.faculteId(), a.dateDebut(), a.dateFin())).toList()))
				.optional();
	}

	long nombre(Source source) {
		return jdbc.sql("select count(*) from " + source.table()).query(Long.class).single();
	}

	Instant derniereMiseAJour(Source source) {
		Timestamp t = jdbc.sql("select max(updated_at) from " + source.table()).query(Timestamp.class).optional()
				.orElse(null);
		return t == null ? null : t.toInstant();
	}

	void vider() {
		jdbc.sql("truncate projection_module, projection_professeur, evenement_traite").update();
	}

	int oublierReceptionsAnciennes(int jours) {
		return jdbc.sql("delete from evenement_traite where traite_le < now() - make_interval(days => ?)").param(jours)
				.update();
	}
}

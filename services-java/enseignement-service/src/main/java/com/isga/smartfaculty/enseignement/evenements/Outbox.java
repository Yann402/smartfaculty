package com.isga.smartfaculty.enseignement.evenements;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.enseignement.commun.CorrelationFilter;

import tools.jackson.databind.json.JsonMapper;

/** V2 : l'événement est enregistré avec la donnée métier. Soit les deux existent, soit aucun des deux. */
@Component
@Profile("kafka")
public class Outbox implements Publication {

	record Ligne(long id, String topic, UUID aggregateId, String correlation, String contenu) {
	}

	private final JdbcClient jdbc;
	private final JsonMapper json;

	Outbox(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY) // refuse d'écrire hors d'une transaction métier
	public void publier(String topic, String type, UUID agregat, long version, Object payload) {
		String correlation = MDC.get(CorrelationFilter.CLE_MDC);
		Evenement<Object> e = new Evenement<>(UUID.randomUUID(), type, Evenement.VERSION_SCHEMA, agregat, version,
				Instant.now(), correlation == null ? "systeme-" + UUID.randomUUID() : correlation, payload);
		jdbc.sql("insert into outbox (event_id, topic, aggregate_id, aggregate_version, contenu) values (?, ?, ?, ?, ?)")
				.params(e.eventId(), topic, agregat, version, json.writeValueAsString(e)).update();
	}

	/** Dernière version déjà confiée à l'outbox pour chaque agrégat d'un topic. */
	public Map<UUID, Long> versionsConnues(String topic) {
		Map<UUID, Long> versions = new HashMap<>();
		jdbc.sql("select aggregate_id, max(aggregate_version) as v from outbox where topic = ? group by aggregate_id")
				.param(topic).query(rs -> {
					versions.put(rs.getObject("aggregate_id", UUID.class), rs.getLong("v"));
				});
		return versions;
	}

	/** Un seul relais à la fois, même avec plusieurs instances : l'ordre des événements est conservé. */
	boolean prendreLeRelais() {
		return jdbc.sql("select pg_try_advisory_xact_lock(7301)").query(Boolean.class).single();
	}

	List<Ligne> enAttente(int maximum) {
		return jdbc.sql("""
				select id, topic, aggregate_id, contenu::json ->> 'correlationId' as correlation, contenu
				from outbox where publie_le is null order by id limit ?""")
				.param(maximum).query(Ligne.class).list();
	}

	void marquerPublie(long id) {
		jdbc.sql("update outbox set publie_le = now() where id = ?").param(id).update();
	}

	long nombreEnAttente() {
		return jdbc.sql("select count(*) from outbox where publie_le is null").query(Long.class).single();
	}

	/** Supprime les anciennes lignes publiées, en gardant la plus récente de chaque agrégat (utile au rattrapage). */
	int purger(Duration anciennete) {
		return jdbc.sql("""
				delete from outbox o where o.publie_le < now() - make_interval(secs => ?)
				  and exists (select 1 from outbox r where r.topic = o.topic and r.aggregate_id = o.aggregate_id and r.id > o.id)""")
				.param((double) anciennete.toSeconds()).update();
	}
}

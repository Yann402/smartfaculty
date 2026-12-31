package com.isga.smartfaculty.enseignement.evenements;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.enseignement.commun.CorrelationFilter;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Lit l'outbox et envoie à Kafka. Si l'application s'arrête entre l'envoi et le marquage, l'événement repart :
 * la livraison est "au moins une fois", d'où des consommateurs idempotents.
 */
@Component
@Profile("kafka")
class RelaisOutbox {

	private static final Logger log = LoggerFactory.getLogger(RelaisOutbox.class);
	private static final int LOT = 100;

	private final Outbox outbox;
	private final KafkaTemplate<String, String> kafka;
	private boolean brokerIndisponible;

	RelaisOutbox(Outbox outbox, KafkaTemplate<String, String> kafka, MeterRegistry metriques) {
		this.outbox = outbox;
		this.kafka = kafka;
		Gauge.builder("smartfaculty.outbox.en.attente", outbox, Outbox::nombreEnAttente)
				.description("Événements pas encore envoyés à Kafka").register(metriques);
	}

	@Scheduled(fixedDelayString = "${smartfaculty.outbox.intervalle-ms:300}")
	@Transactional
	public void relayer() {
		if (!outbox.prendreLeRelais()) {
			return;
		}
		List<Outbox.Ligne> lot = outbox.enAttente(LOT);
		List<CompletableFuture<?>> envois = new ArrayList<>();
		try {
			for (Outbox.Ligne l : lot) {
				// Clé = aggregateId : les événements d'un même agrégat vont dans la même partition, donc restent ordonnés
				MDC.put(CorrelationFilter.CLE_MDC, l.correlation()); // relie la trace de l'envoi à la requête d'origine
				envois.add(kafka.send(l.topic(), l.aggregateId().toString(), l.contenu()));
			}
			for (int i = 0; i < lot.size(); i++) {
				envois.get(i).get(15, TimeUnit.SECONDS);
				outbox.marquerPublie(lot.get(i).id());
			}
			if (brokerIndisponible && !lot.isEmpty()) {
				log.info("Kafka de nouveau disponible, l'outbox se vide");
				brokerIndisponible = false;
			}
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		} catch (Exception ex) {
			// Rien n'est perdu : les lignes non marquées seront reprises au prochain passage
			if (!brokerIndisponible) {
				log.warn("Envoi à Kafka impossible, {} événement(s) en attente : {}", outbox.nombreEnAttente(), ex.getMessage());
				brokerIndisponible = true;
			}
		} finally {
			MDC.remove(CorrelationFilter.CLE_MDC);
		}
	}

	@Scheduled(fixedDelay = 6, timeUnit = TimeUnit.HOURS, initialDelay = 1)
	@Transactional
	public void purger() {
		int n = outbox.purger(Duration.ofDays(7));
		if (n > 0) {
			log.info("Outbox : {} ligne(s) ancienne(s) supprimée(s)", n);
		}
	}
}

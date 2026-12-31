package com.isga.smartfaculty.enseignement.projections;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.isga.smartfaculty.enseignement.commun.MetierException;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;

/** État de fraîcheur des projections, reconstruction complète, réconciliation et rejeu des messages en échec. */
@Component
@Profile("kafka")
public class Synchronisation {

	public record EtatSource(String topic, long elements, long retard, long enEchec, Instant derniereMiseAJour) {
	}

	public record Rejeu(int traites, int restants) {
	}

	private static final Logger log = LoggerFactory.getLogger(Synchronisation.class);
	private static final String GROUPE_REJEU = ConsommateurEvenements.GROUPE + "-rejeu-dlt";
	private static final long INCONNU = -1;

	private final Projections projections;
	private final TraitementEvenements traitement;
	private final KafkaListenerEndpointRegistry ecouteurs;
	private final ConsumerFactory<String, String> consommateurs;
	private final TransactionTemplate transaction;
	private final Admin admin;
	private final Map<Source, Long> retards = new ConcurrentHashMap<>();

	Synchronisation(Projections projections, TraitementEvenements traitement, KafkaListenerEndpointRegistry ecouteurs,
			ConsumerFactory<String, String> consommateurs, TransactionTemplate transaction, KafkaAdmin config,
			MeterRegistry metriques) {
		this.projections = projections;
		this.traitement = traitement;
		this.ecouteurs = ecouteurs;
		this.consommateurs = consommateurs;
		this.transaction = transaction;
		this.admin = Admin.create(config.getConfigurationProperties());
		for (Source s : Source.values()) {
			Gauge.builder("smartfaculty.projection.retard", () -> retards.getOrDefault(s, INCONNU)).tag("topic", s.topic())
					.description("Messages pas encore appliqués, -1 si Kafka est injoignable").register(metriques);
		}
	}

	/**
	 * Politique de fraîcheur. Un élément absent n'est déclaré inexistant (404) que si la projection est à jour.
	 * Sinon on ne sait pas : 503, plutôt qu'un faux 404.
	 */
	void exigerAJour(Source source) {
		long retard = mesurerRetard(source);
		if (retard != 0 || projections.nombre(source) == 0) {
			log.warn("Projection {} pas prête (retard {})", source.topic(), retard);
			throw MetierException.indisponible("PROJECTION_NON_PRETE",
					"Les données locales ne sont pas encore synchronisées. Aucune affectation n'a été enregistrée.");
		}
	}

	public List<EtatSource> etat() {
		List<EtatSource> etats = new ArrayList<>();
		for (Source s : Source.values()) {
			etats.add(new EtatSource(s.topic(), projections.nombre(s), mesurerRetard(s),
					ecart(s.dlt(), GROUPE_REJEU), projections.derniereMiseAJour(s)));
		}
		return etats;
	}

	/**
	 * Vide les projections puis relit les topics depuis le début. Pendant ce temps, les créations dont la donnée
	 * manque reçoivent 503. À lancer avec une seule instance du service.
	 */
	public void reconstruire() {
		var ecouteur = ecouteurs.getListenerContainer(ConsommateurEvenements.ECOUTEUR);
		ecouteur.stop();
		try {
			// L'offset d'abord : si la remise à zéro échoue, les projections actuelles restent intactes
			Map<TopicPartition, OffsetAndMetadata> debut = new HashMap<>();
			for (Source s : Source.values()) {
				offsets(s.topic(), OffsetSpec.earliest())
						.forEach((partition, o) -> debut.put(partition, new OffsetAndMetadata(o.offset())));
			}
			remettreAuDebut(debut);
			transaction.executeWithoutResult(t -> projections.vider());
			log.info("Reconstruction des projections lancée");
		} catch (Exception ex) {
			log.error("Reconstruction impossible", ex);
			throw MetierException.indisponible("RECONSTRUCTION_IMPOSSIBLE",
					"Kafka est injoignable ou une autre instance consomme encore. Réessayez.");
		} finally {
			ecouteur.start();
		}
	}

	/** Le broker met un instant à constater le départ du consommateur : on réessaie brièvement. */
	private void remettreAuDebut(Map<TopicPartition, OffsetAndMetadata> debut) throws Exception {
		for (int essai = 1;; essai++) {
			try {
				admin.alterConsumerGroupOffsets(ConsommateurEvenements.GROUPE, debut).all().get(5, TimeUnit.SECONDS);
				return;
			} catch (ExecutionException ex) {
				if (essai == 5) {
					throw ex;
				}
				Thread.sleep(500);
			}
		}
	}

	/** Retraite les messages du DLT, une fois la cause corrigée. S'arrête au premier message qui échoue encore. */
	public synchronized Rejeu rejouerEchecs() {
		int traites = 0;
		for (Source s : Source.values()) {
			try (Consumer<String, String> c = consommateurs.createConsumer(GROUPE_REJEU, "")) {
				TopicPartition partition = new TopicPartition(s.dlt(), 0);
				c.assign(List.of(partition));
				long fin = c.endOffsets(List.of(partition)).get(partition);
				boolean continuer = true;
				while (continuer && c.position(partition) < fin) {
					for (ConsumerRecord<String, String> m : c.poll(Duration.ofSeconds(2))) {
						try {
							traitement.traiter(s, m.value());
							c.commitSync(Map.of(partition, new OffsetAndMetadata(m.offset() + 1)));
							traites++;
						} catch (RuntimeException ex) {
							log.warn("Rejeu {}@{} encore en échec : {}", s.dlt(), m.offset(), ex.getMessage());
							continuer = false;
							break;
						}
					}
				}
			}
		}
		int restants = 0;
		for (Source s : Source.values()) {
			restants += (int) Math.max(0, ecart(s.dlt(), GROUPE_REJEU));
		}
		return new Rejeu(traites, restants);
	}

	@Scheduled(fixedDelayString = "${smartfaculty.reconciliation-ms:60000}")
	void reconcilier() {
		int n = traitement.reconcilier();
		if (n > 0) {
			log.warn("Réconciliation : {} affectation(s) à réexaminer", n);
		}
	}

	@Scheduled(fixedDelay = 15_000)
	void mesurer() {
		for (Source s : Source.values()) {
			mesurerRetard(s);
		}
	}

	@Scheduled(fixedDelay = 6, timeUnit = TimeUnit.HOURS)
	void purger() {
		projections.oublierReceptionsAnciennes(30);
	}

	private long mesurerRetard(Source s) {
		long r = ecart(s.topic(), ConsommateurEvenements.GROUPE);
		retards.put(s, r);
		return r;
	}

	/** Messages présents dans le topic et pas encore validés par le groupe (consumer lag), -1 si inconnu. */
	private long ecart(String topic, String groupe) {
		try {
			Map<TopicPartition, OffsetAndMetadata> lus = admin.listConsumerGroupOffsets(groupe)
					.partitionsToOffsetAndMetadata().get(3, TimeUnit.SECONDS);
			Map<TopicPartition, ListOffsetsResultInfo> debuts = offsets(topic, OffsetSpec.earliest());
			long total = 0;
			for (var fin : offsets(topic, OffsetSpec.latest()).entrySet()) {
				OffsetAndMetadata lu = lus.get(fin.getKey());
				total += fin.getValue().offset() - (lu == null ? debuts.get(fin.getKey()).offset() : lu.offset());
			}
			return total;
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return INCONNU;
		} catch (Exception ex) {
			return INCONNU;
		}
	}

	private Map<TopicPartition, ListOffsetsResultInfo> offsets(String topic, OffsetSpec position) throws Exception {
		Map<TopicPartition, OffsetSpec> demande = new HashMap<>();
		admin.describeTopics(List.of(topic)).allTopicNames().get(3, TimeUnit.SECONDS).get(topic).partitions()
				.forEach(p -> demande.put(new TopicPartition(topic, p.partition()), position));
		return admin.listOffsets(demande).all().get(3, TimeUnit.SECONDS);
	}

	@PreDestroy
	void fermer() {
		admin.close(Duration.ofSeconds(2));
	}
}

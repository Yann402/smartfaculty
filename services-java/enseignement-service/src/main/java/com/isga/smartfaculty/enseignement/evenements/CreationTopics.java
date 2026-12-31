package com.isga.smartfaculty.enseignement.evenements;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Spring ne tente de créer les topics qu'une fois, au démarrage. Si Kafka répond trop tard, ils n'existeraient jamais
 * et l'outbox resterait bloquée : on réessaie donc jusqu'à la réussite.
 */
@Component
@Profile("kafka")
class CreationTopics {

	private static final Logger log = LoggerFactory.getLogger(CreationTopics.class);

	private final KafkaAdmin admin;
	private boolean prets;

	CreationTopics(KafkaAdmin admin) {
		this.admin = admin;
	}

	@Scheduled(fixedDelay = 10_000, initialDelay = 2_000)
	void creer() {
		if (prets) {
			return;
		}
		admin.setFatalIfBrokerNotAvailable(true); // pour connaître le résultat au lieu d'un simple message dans les logs
		try {
			prets = admin.initialize();
			if (prets) {
				log.info("Topics Kafka vérifiés");
			}
		} catch (RuntimeException ex) {
			log.warn("Topics Kafka pas encore créés, nouvel essai dans 10 s : {}", ex.getMessage());
		} finally {
			admin.setFatalIfBrokerNotAvailable(false);
		}
	}
}

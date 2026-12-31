package com.isga.smartfaculty.professeur.evenements;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.professeur.depot.ProfesseurRepository;
import com.isga.smartfaculty.professeur.domaine.Professeur;

/**
 * Au démarrage en V2, publie ce que Kafka ne connaît pas encore : données de démonstration, ou modifications
 * faites pendant que l'application tournait en V1. C'est ce qui permet de passer de V1 à V2 sans script de migration.
 */
@Component
@Profile("kafka")
class Rattrapage {

	private static final Logger log = LoggerFactory.getLogger(Rattrapage.class);

	private final ProfesseurRepository depot;
	private final Outbox outbox;

	Rattrapage(ProfesseurRepository depot, Outbox outbox) {
		this.depot = depot;
		this.outbox = outbox;
	}

	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void rattraper() {
		Map<UUID, Long> connues = outbox.versionsConnues(KafkaConfig.TOPIC);
		int n = 0;
		for (Professeur x : depot.findAll()) {
			if (connues.getOrDefault(x.getId(), -1L) < x.getVersion()) {
				outbox.publier(KafkaConfig.TOPIC, ProfesseurPayload.type(x), x.getId(), x.getVersion(), ProfesseurPayload.de(x));
				n++;
			}
		}
		if (n > 0) {
			log.info("Rattrapage : {} professeur(s) à publier", n);
		}
	}
}

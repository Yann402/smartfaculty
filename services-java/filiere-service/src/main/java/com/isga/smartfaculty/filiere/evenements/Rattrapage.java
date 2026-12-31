package com.isga.smartfaculty.filiere.evenements;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.filiere.depot.ModuleAcademiqueRepository;
import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;

/**
 * Au démarrage en V2, publie ce que Kafka ne connaît pas encore : données de démonstration, ou modifications
 * faites pendant que l'application tournait en V1. C'est ce qui permet de passer de V1 à V2 sans script de migration.
 */
@Component
@Profile("kafka")
class Rattrapage {

	private static final Logger log = LoggerFactory.getLogger(Rattrapage.class);

	private final ModuleAcademiqueRepository depot;
	private final Outbox outbox;

	Rattrapage(ModuleAcademiqueRepository depot, Outbox outbox) {
		this.depot = depot;
		this.outbox = outbox;
	}

	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void rattraper() {
		Map<UUID, Long> connues = outbox.versionsConnues(KafkaConfig.TOPIC);
		int n = 0;
		for (ModuleAcademique x : depot.findAll()) {
			if (connues.getOrDefault(x.getId(), -1L) < x.getVersion()) {
				outbox.publier(KafkaConfig.TOPIC, ModulePayload.type(x), x.getId(), x.getVersion(), ModulePayload.de(x));
				n++;
			}
		}
		if (n > 0) {
			log.info("Rattrapage : {} module(s) à publier", n);
		}
	}
}

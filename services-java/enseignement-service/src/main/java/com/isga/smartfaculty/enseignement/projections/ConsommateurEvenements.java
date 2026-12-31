package com.isga.smartfaculty.enseignement.projections;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.isga.smartfaculty.enseignement.commun.CorrelationFilter;

/** Reçoit les messages Kafka. Une exception ici déclenche les nouvelles tentatives puis le DLT (voir ConsommationConfig). */
@Component
@Profile("kafka")
class ConsommateurEvenements {

	static final String GROUPE = "enseignement-service";
	static final String ECOUTEUR = "projections";

	private final TraitementEvenements traitement;

	ConsommateurEvenements(TraitementEvenements traitement) {
		this.traitement = traitement;
	}

	@KafkaListener(id = ECOUTEUR, groupId = GROUPE, topics = { "module.events", "professeur.events" })
	void recevoir(ConsumerRecord<String, String> message) {
		MDC.put(CorrelationFilter.CLE_MDC, message.topic() + "-" + message.partition() + "-" + message.offset());
		try {
			traitement.traiter(Source.duTopic(message.topic()), message.value());
		} finally {
			MDC.remove(CorrelationFilter.CLE_MDC);
		}
	}
}

package com.isga.smartfaculty.enseignement.projections;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import com.isga.smartfaculty.enseignement.projections.TraitementEvenements.MessageInvalideException;

import tools.jackson.core.JacksonException;

/** Politique d'erreur : quelques tentatives espacées pour une panne passagère, puis Dead Letter Topic. */
@Configuration
@Profile("kafka")
class ConsommationConfig {

	private static final Logger log = LoggerFactory.getLogger(ConsommationConfig.class);

	@Bean
	KafkaAdmin.NewTopics topicsConsommes(@Value("${smartfaculty.kafka.partitions}") int partitions,
			@Value("${smartfaculty.kafka.replicas}") int replicas) {
		return new KafkaAdmin.NewTopics(dlt(Source.MODULES, replicas), dlt(Source.PROFESSEURS, replicas));
	}

	private static NewTopic dlt(Source s, int replicas) {
		return TopicBuilder.name(s.dlt()).partitions(1).replicas(replicas)
				.config("retention.ms", String.valueOf(30L * 24 * 3600 * 1000)).build();
	}

	@Bean
	DefaultErrorHandler politiqueErreursKafka(KafkaTemplate<Object, Object> kafka,
			@Value("${smartfaculty.kafka.duree-tentatives-ms:15000}") long duree) {
		DeadLetterPublishingRecoverer dlt = new DeadLetterPublishingRecoverer(kafka, (message, ex) -> {
			log.error("Message {}-{}@{} envoyé au DLT : {}", message.topic(), message.partition(), message.offset(),
					ex.getCause() == null ? ex.getMessage() : ex.getCause().getMessage());
			return new TopicPartition(Source.duTopic(message.topic()).dlt(), 0);
		});
		ExponentialBackOff attente = new ExponentialBackOff(500, 2);
		attente.setMaxInterval(5000);
		attente.setMaxElapsedTime(duree);
		DefaultErrorHandler gestion = new DefaultErrorHandler(dlt, attente);
		// Erreurs permanentes : inutile de réessayer
		gestion.addNotRetryableExceptions(JacksonException.class, MessageInvalideException.class,
				NonTransientDataAccessException.class);
		return gestion;
	}
}

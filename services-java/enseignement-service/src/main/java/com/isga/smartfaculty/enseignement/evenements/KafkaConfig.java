package com.isga.smartfaculty.enseignement.evenements;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Active la partie événementielle (V2) et crée le topic dont ce service est propriétaire.
 * Les réglages n'ont pas de valeur par défaut : sans application-kafka.yml, le service refuse de démarrer
 * au lieu de chercher Kafka au mauvais endroit.
 */
@Configuration
@Profile("kafka")
@EnableScheduling
public class KafkaConfig {

	public static final String TOPIC = "enseignement.events";

	/**
	 * Compaction : Kafka garde au moins le dernier événement de chaque agrégat, sans limite de durée.
	 * Comme chaque événement porte l'état complet, une projection peut toujours être reconstruite depuis le début.
	 */
	@Bean
	NewTopic topic(@Value("${smartfaculty.kafka.partitions}") int partitions,
			@Value("${smartfaculty.kafka.replicas}") int replicas) {
		return TopicBuilder.name(TOPIC).partitions(partitions).replicas(replicas)
				.config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_COMPACT).build();
	}
}

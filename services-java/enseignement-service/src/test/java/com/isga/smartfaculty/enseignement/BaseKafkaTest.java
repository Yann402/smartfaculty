package com.isga.smartfaculty.enseignement;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.kafka.KafkaContainer;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

/** V2 : vrai PostgreSQL et vrai Kafka. */
@ActiveProfiles("kafka")
abstract class BaseKafkaTest extends BaseIntegrationTest {

	@ServiceConnection
	static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.2");

	static {
		KAFKA.start();
	}

	/** Attend au moins "nombre" messages pour cette clé, dans l'ordre d'arrivée. */
	static List<ConsumerRecord<String, String>> lire(String topic, String cle, int nombre) {
		List<ConsumerRecord<String, String>> recus = new ArrayList<>();
		try (KafkaConsumer<String, String> c = new KafkaConsumer<>(Map.of(
				ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
				ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new StringDeserializer(), new StringDeserializer())) {
			c.subscribe(List.of(topic));
			long fin = System.currentTimeMillis() + 20_000;
			while (recus.size() < nombre && System.currentTimeMillis() < fin) {
				c.poll(Duration.ofMillis(300)).forEach(m -> {
					if (cle.equals(m.key())) {
						recus.add(m);
					}
				});
			}
		}
		assertThat(recus).as("messages de " + topic + " pour " + cle).hasSizeGreaterThanOrEqualTo(nombre);
		return recus;
	}

	/** Test de contrat : le message réellement émis respecte le schéma partagé avec les consommateurs. */
	static void verifierContrat(String schema, String message) throws Exception {
		String contrat = Files.readString(Path.of("../../contracts/evenements", schema));
		assertThat(SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(contrat)
				.validate(message, InputFormat.JSON)).isEmpty();
	}
}

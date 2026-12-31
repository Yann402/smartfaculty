package com.isga.smartfaculty.enseignement;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Démarre un vrai PostgreSQL jetable : les migrations Flyway et les contraintes SQL sont réellement testées. */
@SpringBootTest
@Import(BaseIntegrationTest.UtilisateurParDefaut.class)
@AutoConfigureMockMvc
public abstract class BaseIntegrationTest {

	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	static {
		POSTGRES.start(); // un seul conteneur partagé par toutes les classes de test
	}

	/** Par défaut les requêtes de test viennent d'un administrateur global ; un test peut choisir un autre utilisateur. */
	@TestConfiguration
	static class UtilisateurParDefaut {

		@Bean
		MockMvcBuilderCustomizer adminParDefaut() {
			return b -> b.defaultRequest(get("/").with(Jetons.adminGlobal()));
		}
	}

	@Autowired
	protected MockMvcTester mvc;
}

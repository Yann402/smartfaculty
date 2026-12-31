package com.isga.smartfaculty.config;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

@SpringBootApplication
@EnableConfigServer
public class ConfigServiceApplication {

	private static final Logger log = LoggerFactory.getLogger(ConfigServiceApplication.class);

	public static void main(String[] args) throws Exception {
		String distant = System.getenv("CONFIG_GIT_URI");
		if (distant == null || distant.isBlank()) {
			// Développement : le dossier config-repository est suivi et transformé en dépôt Git local
			DepotLocal depot = DepotLocal.creer(Path.of(System.getenv().getOrDefault("CONFIG_SOURCE", "../../config-repository")));
			System.setProperty("CONFIG_GIT_URI", depot.uri());
			suivre(depot);
		}
		SpringApplication.run(ConfigServiceApplication.class, args);
	}

	private static void suivre(DepotLocal depot) {
		Executors.newSingleThreadScheduledExecutor(tache -> {
			Thread t = new Thread(tache, "suivi-configuration");
			t.setDaemon(true);
			return t;
		}).scheduleWithFixedDelay(() -> {
			try {
				if (depot.synchroniser()) {
					log.info("Configuration modifiée et commitée : redémarrer les services concernés pour l'appliquer");
				}
			} catch (Exception ex) {
				log.warn("Suivi de la configuration : {}", ex.getMessage());
			}
		}, 3, 3, TimeUnit.SECONDS);
	}
}

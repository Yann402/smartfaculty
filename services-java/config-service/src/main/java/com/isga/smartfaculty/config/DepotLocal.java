package com.isga.smartfaculty.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;

/**
 * Tient à jour un dépôt Git local à partir du dossier de configuration.
 * Chaque changement devient un commit, sans redémarrer config-service.
 */
final class DepotLocal {

	private final Path source;
	private final Path depot;

	private DepotLocal(Path source, Path depot) {
		this.source = source;
		this.depot = depot;
	}

	static DepotLocal creer(Path source) throws IOException, GitAPIException {
		Path depot = Files.createTempDirectory("config-repository");
		Git.init().setDirectory(depot.toFile()).setInitialBranch("main").call().close();
		DepotLocal d = new DepotLocal(source, depot);
		if (!d.synchroniser()) {
			throw new IllegalStateException("Aucun fichier .yml dans " + source.toAbsolutePath());
		}
		return d;
	}

	/** Copie les différences et les commite. Renvoie faux si rien n'a changé. */
	boolean synchroniser() throws IOException, GitAPIException {
		boolean change = false;
		List<Path> actuels = fichiers(source);
		for (Path f : actuels) {
			Path cible = depot.resolve(f.getFileName().toString());
			byte[] contenu = Files.readAllBytes(f);
			if (!Files.exists(cible) || !Arrays.equals(contenu, Files.readAllBytes(cible))) {
				Files.write(cible, contenu);
				change = true;
			}
		}
		for (Path ancien : fichiers(depot)) {
			if (actuels.stream().noneMatch(f -> f.getFileName().toString().equals(ancien.getFileName().toString()))) {
				Files.delete(ancien);
				change = true;
			}
		}
		if (change) {
			try (Git git = Git.open(depot.toFile())) {
				git.add().addFilepattern(".").call();
				git.add().setUpdate(true).addFilepattern(".").call(); // prend aussi en compte les suppressions
				git.commit().setSign(false).setAuthor("config-service", "config@smartfaculty.local")
						.setCommitter("config-service", "config@smartfaculty.local")
						.setMessage("Mise à jour de la configuration").call();
			}
		}
		return change;
	}

	String uri() {
		return depot.toUri().toString();
	}

	private static List<Path> fichiers(Path dossier) throws IOException {
		try (Stream<Path> s = Files.list(dossier)) {
			return s.filter(f -> f.toString().endsWith(".yml")).toList();
		}
	}
}

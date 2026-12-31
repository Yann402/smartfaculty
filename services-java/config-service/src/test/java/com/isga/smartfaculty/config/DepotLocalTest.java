package com.isga.smartfaculty.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DepotLocalTest {

	@TempDir
	Path source;

	@Test
	void unFichierAjouteApresLeDemarrage_estCommite() throws Exception {
		Files.writeString(source.resolve("application.yml"), "a: 1");
		DepotLocal depot = DepotLocal.creer(source);
		assertThat(depot.synchroniser()).isFalse();

		Files.writeString(source.resolve("application-kafka.yml"), "b: 2");
		assertThat(depot.synchroniser()).isTrue();
		Files.delete(source.resolve("application.yml"));
		assertThat(depot.synchroniser()).isTrue();

		Path copie = Path.of(URI.create(depot.uri()));
		assertThat(copie.resolve("application-kafka.yml")).exists();
		assertThat(copie.resolve("application.yml")).doesNotExist();
		try (Git git = Git.open(copie.toFile())) {
			assertThat(git.log().call()).hasSize(3);
			assertThat(git.status().call().isClean()).isTrue();
		}
	}
}

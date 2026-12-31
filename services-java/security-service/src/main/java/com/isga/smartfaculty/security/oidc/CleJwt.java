package com.isga.smartfaculty.security.oidc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.util.UUID;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;

/**
 * Paire de clés RSA qui signe les jetons. Elle est générée au premier démarrage puis relue :
 * sinon, chaque redémarrage invaliderait tous les jetons. La clé privée ne quitte jamais ce service.
 */
final class CleJwt {

	private CleJwt() {
	}

	static JWKSet chargerOuCreer(Path fichier) {
		try {
			if (Files.exists(fichier)) {
				return JWKSet.parse(Files.readString(fichier));
			}
			JWKSet cles = new JWKSet(new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate());
			Files.createDirectories(fichier.toAbsolutePath().getParent());
			Files.writeString(fichier, cles.toString(false)); // false : inclut la partie privée
			fichier.toFile().setReadable(false, false);
			fichier.toFile().setReadable(true, true);
			return cles;
		} catch (IOException | ParseException | JOSEException e) {
			throw new IllegalStateException("Clé de signature inutilisable : " + fichier, e);
		}
	}
}

package com.isga.smartfaculty.security.oidc;

import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/** Seule page servie ici : le mot de passe n'est jamais saisi dans l'application React. */
@RestController
class PageConnexion {

	private static final String PAGE = """
			<!doctype html>
			<html lang="fr">
			<head>
			<meta charset="utf-8">
			<meta name="viewport" content="width=device-width, initial-scale=1">
			<title>Connexion | SmartFaculty</title>
			<link rel="stylesheet" href="/connexion/page.css">
			</head>
			<body>
			<main>
			<h1>Connexion</h1>
			<form method="post" action="/login">
			%s
			<label>Nom d'utilisateur<input name="username" autocomplete="username" autocapitalize="none" required autofocus></label>
			<label>Mot de passe<input name="password" type="password" autocomplete="current-password" required></label>
			<input type="hidden" name="_csrf" value="%s">
			<button type="submit">Se connecter</button>
			</form>
			</main>
			</body>
			</html>
			""";

	@GetMapping(path = "/login", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
	String page(CsrfToken csrf, @RequestParam(required = false) String error) {
		// Même message pour un compte inconnu, désactivé ou un mauvais mot de passe
		String erreur = error == null ? ""
				: "<p class=\"erreur\" role=\"alert\">Nom d'utilisateur ou mot de passe incorrect.</p>";
		return PAGE.formatted(erreur, HtmlUtils.htmlEscape(csrf.getToken()));
	}
}

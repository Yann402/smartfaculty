package com.isga.smartfaculty.security.oidc;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Navigateur non connecté : page de connexion, sauf si l'application demande un renouvellement silencieux (prompt=none).
 * OpenID Connect impose alors de répondre login_required sans rien afficher.
 */
class ConnexionRequise extends LoginUrlAuthenticationEntryPoint {

	private final RegisteredClientRepository clients;

	ConnexionRequise(RegisteredClientRepository clients) {
		super("/login");
		this.clients = clients;
	}

	@Override
	public void commence(HttpServletRequest requete, HttpServletResponse reponse, AuthenticationException ex)
			throws IOException, ServletException {
		String retour = requete.getParameter("redirect_uri");
		if (!"none".equals(requete.getParameter("prompt")) || !estDeclaree(requete.getParameter("client_id"), retour)) {
			super.commence(requete, reponse, ex);
			return;
		}
		String etat = requete.getParameter("state");
		UriComponentsBuilder adresse = UriComponentsBuilder.fromUriString(retour)
				.queryParam("error", "login_required");
		if (etat != null) {
			adresse.queryParam("state", "{etat}");
		}
		reponse.sendRedirect(adresse.encode().buildAndExpand(etat == null ? "" : etat).toUriString());
	}

	/** Jamais de redirection vers une adresse non déclarée. */
	private boolean estDeclaree(String clientId, String retour) {
		RegisteredClient client = clientId == null ? null : clients.findByClientId(clientId);
		return client != null && client.getRedirectUris().contains(retour);
	}
}

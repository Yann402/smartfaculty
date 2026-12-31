package com.isga.smartfaculty.enseignement.securite;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Droits de l'utilisateur courant, lus dans son JWT.
 * Le rôle seul ne suffit pas : on contrôle aussi le périmètre (facultés, filières).
 */
@Component
public class Acces {

	public boolean a(String role) {
		return jeton().getAuthorities().stream().anyMatch(x -> ("ROLE_" + role).equals(x.getAuthority()));
	}

	public boolean estAdminGlobal() {
		return a("ADMIN_GLOBAL");
	}

	public Set<UUID> facultes() {
		return identifiants("facultes");
	}

	public Set<UUID> filieres() {
		return identifiants("filieres");
	}

	/** Fiche professeur liée au compte, ou null. */
	public UUID professeurId() {
		String id = jeton().getToken().getClaimAsString("professeur_id");
		return id == null ? null : UUID.fromString(id);
	}

	public void exigerAdminGlobal() {
		exiger(estAdminGlobal());
	}

	/** Administrateur global, ou administrateur de CETTE faculté. */
	public boolean administre(UUID faculteId) {
		return estAdminGlobal() || (a("ADMIN_FACULTE") && facultes().contains(faculteId));
	}

	/** Comme ci-dessus, ou coordinateur de CETTE filière. */
	public boolean gere(UUID faculteId, UUID filiereId) {
		return administre(faculteId) || (a("COORDINATEUR") && filieres().contains(filiereId));
	}

	public void exiger(boolean autorise) {
		if (!autorise) {
			throw new AccessDeniedException("Opération hors de votre périmètre.");
		}
	}

	private Set<UUID> identifiants(String claim) {
		List<String> valeurs = jeton().getToken().getClaimAsStringList(claim);
		return valeurs == null ? Set.of() : valeurs.stream().map(UUID::fromString).collect(Collectors.toSet());
	}

	private JwtAuthenticationToken jeton() {
		if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken t) {
			return t;
		}
		throw new AccessDeniedException("Aucun utilisateur authentifié.");
	}
}

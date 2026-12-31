package com.isga.smartfaculty.security.compte;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class Dtos {

	private Dtos() {
	}

	public record CompteCreation(@NotNull @Pattern(regexp = "[a-z0-9._-]{3,60}") String nomUtilisateur,
			@NotNull @Size(min = 10, max = 72) String motDePasse, @NotBlank @Size(max = 150) String nomAffiche,
			@NotBlank @Email @Size(max = 150) String email, UUID professeurId, @NotEmpty Set<@NotNull Role> roles,
			Set<@NotNull UUID> facultes, Set<@NotNull UUID> filieres) {

		@Override
		public String toString() {
			return "CompteCreation[" + nomUtilisateur + "]"; // le mot de passe ne doit jamais finir dans un log
		}
	}

	public record CompteModification(@NotBlank @Size(max = 150) String nomAffiche,
			@NotBlank @Email @Size(max = 150) String email, UUID professeurId, @NotEmpty Set<@NotNull Role> roles,
			Set<@NotNull UUID> facultes, Set<@NotNull UUID> filieres) {
	}

	public record StatutRequete(@NotNull Boolean actif) {
	}

	public record MotDePasseRequete(@NotNull @Size(min = 10, max = 72) String motDePasse) {

		@Override
		public String toString() {
			return "MotDePasseRequete[masqué]";
		}
	}

	public record CompteReponse(UUID id, String nomUtilisateur, String nomAffiche, String email, UUID professeurId,
			boolean actif, Set<Role> roles, Set<UUID> facultes, Set<UUID> filieres, long version) {
		static CompteReponse de(Compte c) {
			return new CompteReponse(c.getId(), c.getNomUtilisateur(), c.getNomAffiche(), c.getEmail(),
					c.getProfesseurId(), c.isActif(), Set.copyOf(c.getRoles()), Set.copyOf(c.getFacultes()),
					Set.copyOf(c.getFilieres()), c.getVersion());
		}
	}
}

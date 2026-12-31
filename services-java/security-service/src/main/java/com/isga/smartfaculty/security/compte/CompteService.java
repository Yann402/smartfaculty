package com.isga.smartfaculty.security.compte;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.security.commun.MetierException;
import com.isga.smartfaculty.security.commun.PageReponse;
import com.isga.smartfaculty.security.compte.Dtos.CompteCreation;
import com.isga.smartfaculty.security.compte.Dtos.CompteModification;
import com.isga.smartfaculty.security.compte.Dtos.CompteReponse;
import com.isga.smartfaculty.security.securite.Acces;

@Service
@Transactional
public class CompteService {

	/** Rôles qu'un administrateur de faculté peut attribuer dans son périmètre (délégation). */
	private static final Set<Role> DELEGABLES = EnumSet.of(Role.COORDINATEUR, Role.ENSEIGNANT, Role.ETUDIANT);

	private final CompteRepository depot;
	private final PasswordEncoder encodeur;
	private final Journal journal;
	private final Acces acces;

	public CompteService(CompteRepository depot, PasswordEncoder encodeur, Journal journal, Acces acces) {
		this.depot = depot;
		this.encodeur = encodeur;
		this.journal = journal;
		this.acces = acces;
	}

	@Transactional(readOnly = true)
	public PageReponse<CompteReponse> lister(Pageable page) {
		if (acces.estAdminGlobal()) {
			return PageReponse.de(depot.findAll(page).map(CompteReponse::de));
		}
		acces.exiger(acces.a("ADMIN_FACULTE") && !acces.facultes().isEmpty());
		return PageReponse.de(depot.desFacultes(acces.facultes(), page).map(CompteReponse::de));
	}

	@Transactional(readOnly = true)
	public CompteReponse moi() {
		return CompteReponse.de(depot.findByNomUtilisateur(utilisateurCourant())
				.orElseThrow(() -> MetierException.introuvable("COMPTE_INTROUVABLE", "Compte introuvable.")));
	}

	@Transactional(readOnly = true)
	public CompteReponse consulter(UUID id) {
		return CompteReponse.de(gerable(id));
	}

	public CompteReponse creer(CompteCreation r) {
		exigerDelegation(r.roles(), r.facultes());
		String email = r.email().toLowerCase(Locale.ROOT);
		if (depot.existsByNomUtilisateur(r.nomUtilisateur()) || depot.existsByEmail(email)) {
			throw MetierException.conflit("DOUBLON", "Nom d'utilisateur ou email déjà utilisé.");
		}
		Compte c = new Compte(r.nomUtilisateur(), encodeur.encode(r.motDePasse()));
		c.modifier(r.nomAffiche(), email, r.professeurId(), r.roles(), r.facultes(), r.filieres());
		return enregistrer(c, "CREATION_COMPTE");
	}

	public CompteReponse modifier(UUID id, CompteModification r) {
		Compte c = gerable(id);
		exigerDelegation(r.roles(), r.facultes());
		String email = r.email().toLowerCase(Locale.ROOT);
		if (depot.existsByEmailAndIdNot(email, id)) {
			throw MetierException.conflit("DOUBLON", "Email déjà utilisé.");
		}
		c.modifier(r.nomAffiche(), email, r.professeurId(), r.roles(), r.facultes(), r.filieres());
		return enregistrer(c, "MODIFICATION_COMPTE");
	}

	public CompteReponse changerStatut(UUID id, boolean actif) {
		Compte c = gerable(id);
		if (!actif && c.getNomUtilisateur().equals(utilisateurCourant())) {
			throw MetierException.conflit("AUTO_DESACTIVATION", "Vous ne pouvez pas désactiver votre propre compte.");
		}
		c.setActif(actif);
		return enregistrer(c, actif ? "ACTIVATION_COMPTE" : "DESACTIVATION_COMPTE");
	}

	public CompteReponse changerMotDePasse(UUID id, String motDePasse) {
		Compte c = gerable(id);
		c.setMotDePasse(encodeur.encode(motDePasse));
		return enregistrer(c, "CHANGEMENT_MOT_DE_PASSE");
	}

	private CompteReponse enregistrer(Compte c, String action) {
		CompteReponse r = CompteReponse.de(depot.saveAndFlush(c));
		journal.tracer(utilisateurCourant(), action, c.getNomUtilisateur());
		return r;
	}

	private Compte gerable(UUID id) {
		Compte c = depot.findById(id)
				.orElseThrow(() -> MetierException.introuvable("COMPTE_INTROUVABLE", "Compte introuvable : " + id));
		exigerDelegation(c.getRoles(), c.getFacultes());
		return c;
	}

	/** Sans ce contrôle, un administrateur de faculté pourrait se fabriquer un compte administrateur global. */
	private void exigerDelegation(Set<Role> roles, Set<UUID> facultes) {
		acces.exiger(acces.estAdminGlobal() || (acces.a("ADMIN_FACULTE") && DELEGABLES.containsAll(roles)
				&& facultes != null && !facultes.isEmpty() && acces.facultes().containsAll(facultes)));
	}

	private static String utilisateurCourant() {
		return SecurityContextHolder.getContext().getAuthentication().getName();
	}
}

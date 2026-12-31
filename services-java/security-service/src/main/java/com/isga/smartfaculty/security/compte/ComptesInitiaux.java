package com.isga.smartfaculty.security.compte;

import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crée l'administrateur et les comptes de démonstration. Les mots de passe viennent du fichier .env. */
@Component
public class ComptesInitiaux implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(ComptesInitiaux.class);

	// Mêmes identifiants que les jeux de démonstration de filiere-service et professeur-service
	private static final UUID FST = UUID.fromString("10000000-0000-4000-8000-000000000001");
	private static final UUID FEG = UUID.fromString("10000000-0000-4000-8000-000000000002");
	private static final UUID MASTER_IA = UUID.fromString("30000000-0000-4000-8000-000000000001");
	private static final UUID ALAOUI = UUID.fromString("80000000-0000-4000-8000-000000000001");

	private final CompteRepository depot;
	private final PasswordEncoder encodeur;
	private final String admin;
	private final String demo;

	public ComptesInitiaux(CompteRepository depot, PasswordEncoder encodeur,
			@Value("${smartfaculty.comptes.admin-mot-de-passe}") String admin,
			@Value("${smartfaculty.comptes.demo-mot-de-passe}") String demo) {
		this.depot = depot;
		this.encodeur = encodeur;
		this.admin = admin;
		this.demo = demo;
	}

	@Override
	public void run(ApplicationArguments args) {
		creer("admin", admin, "Administration centrale", null, Role.ADMIN_GLOBAL, Set.of(), Set.of());
		creer("admin.fst", demo, "Karim Tazi", null, Role.ADMIN_FACULTE, Set.of(FST), Set.of());
		creer("admin.feg", demo, "Leila Berrada", null, Role.ADMIN_FACULTE, Set.of(FEG), Set.of());
		creer("coord.mia", demo, "Youssef Amrani", null, Role.COORDINATEUR, Set.of(FST), Set.of(MASTER_IA));
		creer("prof.alaoui", demo, "Sara Alaoui", ALAOUI, Role.ENSEIGNANT, Set.of(FST), Set.of());
		creer("etud.mia", demo, "Imane Chraibi", null, Role.ETUDIANT, Set.of(FST), Set.of(MASTER_IA));
	}

	private void creer(String nom, String motDePasse, String affiche, UUID professeur, Role role, Set<UUID> facultes,
			Set<UUID> filieres) {
		if (motDePasse.isBlank() || depot.existsByNomUtilisateur(nom)) {
			return;
		}
		Compte c = new Compte(nom, encodeur.encode(motDePasse));
		c.modifier(affiche, nom + "@smartfaculty.local", professeur, Set.of(role), facultes, filieres);
		depot.save(c);
		log.info("Compte initial créé : {} ({})", nom, role);
	}
}

package com.isga.smartfaculty.enseignement.projections;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.isga.smartfaculty.enseignement.projections.Synchronisation.EtatSource;
import com.isga.smartfaculty.enseignement.projections.Synchronisation.Rejeu;
import com.isga.smartfaculty.enseignement.securite.Acces;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Exploitation des projections (V2 uniquement), réservée à l'administrateur global. */
@RestController
@Profile("kafka")
@RequestMapping("/api/enseignements/projections")
@Tag(name = "Projections Kafka")
public class ProjectionController {

	private final Synchronisation synchronisation;
	private final TraitementEvenements traitement;
	private final Acces acces;

	public ProjectionController(Synchronisation synchronisation, TraitementEvenements traitement, Acces acces) {
		this.synchronisation = synchronisation;
		this.traitement = traitement;
		this.acces = acces;
	}

	@GetMapping
	@Operation(summary = "Nombre d'éléments, retard de consommation et messages en échec")
	public List<EtatSource> etat() {
		acces.exigerAdminGlobal();
		return synchronisation.etat();
	}

	@PostMapping("/reconstruction")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Vider les projections et relire les topics depuis le début")
	public void reconstruire() {
		acces.exigerAdminGlobal();
		synchronisation.reconstruire();
	}

	@PostMapping("/rejeu-echecs")
	@Operation(summary = "Retraiter les messages du Dead Letter Topic")
	public Rejeu rejouer() {
		acces.exigerAdminGlobal();
		return synchronisation.rejouerEchecs();
	}

	@PostMapping("/reconciliation")
	@Operation(summary = "Contrôler toutes les affectations actives contre les projections")
	public Map<String, Integer> reconcilier() {
		acces.exigerAdminGlobal();
		return Map.of("aReexaminer", traitement.reconcilier());
	}
}

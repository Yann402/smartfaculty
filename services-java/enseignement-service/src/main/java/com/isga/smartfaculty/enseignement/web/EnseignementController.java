package com.isga.smartfaculty.enseignement.web;

import java.net.URI;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.isga.smartfaculty.enseignement.commun.PageReponse;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.domaine.TypeEnseignement;
import com.isga.smartfaculty.enseignement.service.EnseignementService;
import com.isga.smartfaculty.enseignement.service.EnseignementService.Criteres;
import com.isga.smartfaculty.enseignement.web.Dtos.ChargeReponse;
import com.isga.smartfaculty.enseignement.web.Dtos.EnseignementReponse;
import com.isga.smartfaculty.enseignement.web.Dtos.EnseignementRequete;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/enseignements")
@Tag(name = "Enseignements")
public class EnseignementController {

	private final EnseignementService service;

	public EnseignementController(EnseignementService service) {
		this.service = service;
	}

	@PostMapping
	@Operation(summary = "Affecter un professeur à un module")
	@ApiResponse(responseCode = "201", description = "Affectation créée après validation")
	@ApiResponse(responseCode = "400", description = "Entrée invalide")
	@ApiResponse(responseCode = "404", description = "Professeur ou module inexistant")
	@ApiResponse(responseCode = "409", description = "Doublon, statut inactif ou périmètre incompatible")
	@ApiResponse(responseCode = "503", description = "Vérification impossible, rien n'est créé")
	public ResponseEntity<EnseignementReponse> creer(@Valid @RequestBody EnseignementRequete requete) {
		EnseignementReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/enseignements/" + cree.id())).body(cree);
	}

	@GetMapping
	public PageReponse<EnseignementReponse> rechercher(@RequestParam(required = false) UUID professeurId,
			@RequestParam(required = false) UUID moduleId, @RequestParam(required = false) UUID faculteId,
			@RequestParam(required = false) UUID filiereId, @RequestParam(required = false) UUID semestreId,
			@RequestParam(required = false) TypeEnseignement type, @RequestParam(required = false) String annee,
			@RequestParam(required = false) StatutEnseignement statut,
			@ParameterObject @PageableDefault(size = 20, sort = "creeLe", direction = Sort.Direction.DESC) Pageable page) {
		return service.rechercher(
				new Criteres(professeurId, moduleId, faculteId, filiereId, semestreId, type, annee, statut), page);
	}

	@GetMapping("/charges")
	@Operation(summary = "Charge horaire d'un professeur, par type")
	public ChargeReponse charge(@RequestParam UUID professeurId, @RequestParam String annee) {
		return service.charge(professeurId, annee);
	}

	@GetMapping("/{id}")
	public EnseignementReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PutMapping("/{id}")
	public EnseignementReponse modifier(@PathVariable UUID id, @Valid @RequestBody EnseignementRequete requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/annulation")
	public EnseignementReponse annuler(@PathVariable UUID id) {
		return service.annuler(id);
	}
}

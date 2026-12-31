package com.isga.smartfaculty.professeur.web;

import java.net.URI;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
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

import com.isga.smartfaculty.professeur.commun.PageReponse;
import com.isga.smartfaculty.professeur.depot.CriteresProfesseur;
import com.isga.smartfaculty.professeur.domaine.StatutProfesseur;
import com.isga.smartfaculty.professeur.service.ProfesseurService;
import com.isga.smartfaculty.professeur.web.Dtos.AffiliationRequete;
import com.isga.smartfaculty.professeur.web.Dtos.ClotureRequete;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurCreation;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurModification;
import com.isga.smartfaculty.professeur.web.Dtos.ProfesseurReponse;
import com.isga.smartfaculty.professeur.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/professeurs")
@Tag(name = "Professeurs")
public class ProfesseurController {

	private final ProfesseurService service;

	public ProfesseurController(ProfesseurService service) {
		this.service = service;
	}

	@GetMapping
	public PageReponse<ProfesseurReponse> rechercher(@RequestParam(required = false) UUID faculteId,
			@RequestParam(required = false) UUID departementId, @RequestParam(required = false) String specialite,
			@RequestParam(required = false) UUID gradeId, @RequestParam(required = false) StatutProfesseur statut,
			@RequestParam(required = false) String q,
			@ParameterObject @PageableDefault(size = 20, sort = "nom") Pageable page) {
		return service.rechercher(new CriteresProfesseur(faculteId, departementId, specialite, gradeId, statut, q), page);
	}

	@GetMapping("/{id}")
	public ProfesseurReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<ProfesseurReponse> creer(@Valid @RequestBody ProfesseurCreation requete) {
		ProfesseurReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/professeurs/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public ProfesseurReponse modifier(@PathVariable UUID id, @Valid @RequestBody ProfesseurModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public ProfesseurReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}

	@PostMapping("/{id}/affiliations")
	public ProfesseurReponse affilier(@PathVariable UUID id, @Valid @RequestBody AffiliationRequete requete) {
		return service.ajouterAffiliation(id, requete);
	}

	@PatchMapping("/{id}/affiliations/{affiliationId}/cloture")
	public ProfesseurReponse cloturer(@PathVariable UUID id, @PathVariable UUID affiliationId,
			@Valid @RequestBody ClotureRequete requete) {
		return service.cloturerAffiliation(id, affiliationId, requete);
	}
}

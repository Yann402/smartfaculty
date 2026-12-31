package com.isga.smartfaculty.filiere.web;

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

import com.isga.smartfaculty.filiere.commun.PageReponse;
import com.isga.smartfaculty.filiere.domaine.Statut;
import com.isga.smartfaculty.filiere.service.DepartementService;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementCreation;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementModification;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementReponse;
import com.isga.smartfaculty.filiere.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/departements")
@Tag(name = "Départements")
public class DepartementController {

	private final DepartementService service;

	public DepartementController(DepartementService service) {
		this.service = service;
	}

	@GetMapping
	public PageReponse<DepartementReponse> lister(@RequestParam(required = false) UUID faculteId, @RequestParam(required = false) String q,
			@RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 20, sort = "code") Pageable page) {
		return service.lister(faculteId, q, statut, page);
	}

	@GetMapping("/{id}")
	public DepartementReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<DepartementReponse> creer(@Valid @RequestBody DepartementCreation requete) {
		DepartementReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/departements/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public DepartementReponse modifier(@PathVariable UUID id, @Valid @RequestBody DepartementModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public DepartementReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}
}

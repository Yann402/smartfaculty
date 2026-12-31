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
import com.isga.smartfaculty.filiere.service.ModuleService;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleCreation;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleModification;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleReponse;
import com.isga.smartfaculty.filiere.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/modules")
@Tag(name = "Modules")
public class ModuleController {

	private final ModuleService service;

	public ModuleController(ModuleService service) {
		this.service = service;
	}

	@GetMapping
	public PageReponse<ModuleReponse> lister(@RequestParam(required = false) UUID faculteId, @RequestParam(required = false) UUID filiereId, @RequestParam(required = false) UUID semestreId, @RequestParam(required = false) String q,
			@RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 20, sort = "code") Pageable page) {
		return service.lister(faculteId, filiereId, semestreId, q, statut, page);
	}

	@GetMapping("/{id}")
	public ModuleReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<ModuleReponse> creer(@Valid @RequestBody ModuleCreation requete) {
		ModuleReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/modules/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public ModuleReponse modifier(@PathVariable UUID id, @Valid @RequestBody ModuleModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public ModuleReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}
}

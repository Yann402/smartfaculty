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
import com.isga.smartfaculty.filiere.service.SemestreService;
import com.isga.smartfaculty.filiere.web.Dtos.ModuleReponse;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreCreation;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreModification;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreReponse;
import com.isga.smartfaculty.filiere.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/semestres")
@Tag(name = "Semestres")
public class SemestreController {

	private final SemestreService service;
	private final ModuleService modules;

	public SemestreController(SemestreService service, ModuleService modules) {
		this.service = service;
		this.modules = modules;
	}

	@GetMapping
	public PageReponse<SemestreReponse> lister(@RequestParam(required = false) UUID filiereId, @RequestParam(required = false) String q,
			@RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 20, sort = "numero") Pageable page) {
		return service.lister(filiereId, q, statut, page);
	}

	@GetMapping("/{id}")
	public SemestreReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<SemestreReponse> creer(@Valid @RequestBody SemestreCreation requete) {
		SemestreReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/semestres/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public SemestreReponse modifier(@PathVariable UUID id, @Valid @RequestBody SemestreModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public SemestreReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}

	@GetMapping("/{id}/modules")
	public PageReponse<ModuleReponse> modules(@PathVariable UUID id, @RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 50, sort = "code") Pageable page) {
		service.consulter(id); // 404 si le parent n'existe pas, plutôt qu'une liste vide trompeuse
		return modules.lister(null, null, id, null, statut, page);
	}
}

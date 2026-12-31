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
import com.isga.smartfaculty.filiere.service.ArborescenceService;
import com.isga.smartfaculty.filiere.service.DepartementService;
import com.isga.smartfaculty.filiere.service.FaculteService;
import com.isga.smartfaculty.filiere.web.Dtos.DepartementReponse;
import com.isga.smartfaculty.filiere.web.Dtos.FaculteReponse;
import com.isga.smartfaculty.filiere.web.Dtos.FaculteRequete;
import com.isga.smartfaculty.filiere.web.Dtos.Noeud;
import com.isga.smartfaculty.filiere.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/facultes")
@Tag(name = "Facultés")
public class FaculteController {

	private final FaculteService service;
	private final DepartementService departements;
	private final ArborescenceService arborescence;

	public FaculteController(FaculteService service, DepartementService departements, ArborescenceService arborescence) {
		this.service = service;
		this.departements = departements;
		this.arborescence = arborescence;
	}

	@GetMapping
	public PageReponse<FaculteReponse> lister(@RequestParam(required = false) String q,
			@RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 20, sort = "code") Pageable page) {
		return service.lister(q, statut, page);
	}

	@GetMapping("/{id}")
	public FaculteReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<FaculteReponse> creer(@Valid @RequestBody FaculteRequete requete) {
		FaculteReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/facultes/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public FaculteReponse modifier(@PathVariable UUID id, @Valid @RequestBody FaculteRequete requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public FaculteReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}

	@GetMapping("/{id}/departements")
	public PageReponse<DepartementReponse> departements(@PathVariable UUID id, @RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 50, sort = "code") Pageable page) {
		service.consulter(id); // 404 si le parent n'existe pas, plutôt qu'une liste vide trompeuse
		return departements.lister(id, null, statut, page);
	}

	@GetMapping("/{id}/arborescence")
	public Noeud arborescence(@PathVariable UUID id) {
		return arborescence.construire(id);
	}
}

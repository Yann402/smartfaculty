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
import com.isga.smartfaculty.filiere.service.FiliereService;
import com.isga.smartfaculty.filiere.service.SemestreService;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereCreation;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereModification;
import com.isga.smartfaculty.filiere.web.Dtos.FiliereReponse;
import com.isga.smartfaculty.filiere.web.Dtos.SemestreReponse;
import com.isga.smartfaculty.filiere.web.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/filieres")
@Tag(name = "Filières")
public class FiliereController {

	private final FiliereService service;
	private final SemestreService semestres;

	public FiliereController(FiliereService service, SemestreService semestres) {
		this.service = service;
		this.semestres = semestres;
	}

	@GetMapping
	public PageReponse<FiliereReponse> lister(@RequestParam(required = false) UUID faculteId, @RequestParam(required = false) UUID departementId, @RequestParam(required = false) String niveau, @RequestParam(required = false) String q,
			@RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 20, sort = "code") Pageable page) {
		return service.lister(faculteId, departementId, niveau, q, statut, page);
	}

	@GetMapping("/{id}")
	public FiliereReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<FiliereReponse> creer(@Valid @RequestBody FiliereCreation requete) {
		FiliereReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/filieres/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public FiliereReponse modifier(@PathVariable UUID id, @Valid @RequestBody FiliereModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public FiliereReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.statut());
	}

	@GetMapping("/{id}/semestres")
	public PageReponse<SemestreReponse> semestres(@PathVariable UUID id, @RequestParam(required = false) Statut statut,
			@ParameterObject @PageableDefault(size = 50, sort = "numero") Pageable page) {
		service.consulter(id); // 404 si le parent n'existe pas, plutôt qu'une liste vide trompeuse
		return semestres.lister(id, null, statut, page);
	}
}

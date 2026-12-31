package com.isga.smartfaculty.security.compte;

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
import org.springframework.web.bind.annotation.RestController;

import com.isga.smartfaculty.security.commun.PageReponse;
import com.isga.smartfaculty.security.compte.Dtos.CompteCreation;
import com.isga.smartfaculty.security.compte.Dtos.CompteModification;
import com.isga.smartfaculty.security.compte.Dtos.CompteReponse;
import com.isga.smartfaculty.security.compte.Dtos.MotDePasseRequete;
import com.isga.smartfaculty.security.compte.Dtos.StatutRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/comptes")
@Tag(name = "Comptes")
public class CompteController {

	private final CompteService service;

	public CompteController(CompteService service) {
		this.service = service;
	}

	@GetMapping
	public PageReponse<CompteReponse> lister(
			@ParameterObject @PageableDefault(size = 20, sort = "nomUtilisateur") Pageable page) {
		return service.lister(page);
	}

	@GetMapping("/moi")
	public CompteReponse moi() {
		return service.moi();
	}

	@GetMapping("/{id}")
	public CompteReponse consulter(@PathVariable UUID id) {
		return service.consulter(id);
	}

	@PostMapping
	public ResponseEntity<CompteReponse> creer(@Valid @RequestBody CompteCreation requete) {
		CompteReponse cree = service.creer(requete);
		return ResponseEntity.created(URI.create("/api/comptes/" + cree.id())).body(cree);
	}

	@PutMapping("/{id}")
	public CompteReponse modifier(@PathVariable UUID id, @Valid @RequestBody CompteModification requete) {
		return service.modifier(id, requete);
	}

	@PatchMapping("/{id}/statut")
	public CompteReponse changerStatut(@PathVariable UUID id, @Valid @RequestBody StatutRequete requete) {
		return service.changerStatut(id, requete.actif());
	}

	@PatchMapping("/{id}/mot-de-passe")
	public CompteReponse changerMotDePasse(@PathVariable UUID id, @Valid @RequestBody MotDePasseRequete requete) {
		return service.changerMotDePasse(id, requete.motDePasse());
	}
}

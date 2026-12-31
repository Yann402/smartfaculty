package com.isga.smartfaculty.professeur.web;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.isga.smartfaculty.professeur.commun.MetierException;
import com.isga.smartfaculty.professeur.depot.GradeRepository;
import com.isga.smartfaculty.professeur.depot.SpecialiteRepository;
import com.isga.smartfaculty.professeur.domaine.Grade;
import com.isga.smartfaculty.professeur.domaine.Specialite;
import com.isga.smartfaculty.professeur.securite.Acces;
import com.isga.smartfaculty.professeur.web.Dtos.GradeReponse;
import com.isga.smartfaculty.professeur.web.Dtos.GradeRequete;
import com.isga.smartfaculty.professeur.web.Dtos.SpecialiteReponse;
import com.isga.smartfaculty.professeur.web.Dtos.SpecialiteRequete;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Listes de référence. Sans logique métier, donc pas de couche service intermédiaire. */
@RestController
@RequestMapping("/api")
@Tag(name = "Grades et spécialités")
public class NomenclatureController {

	private final GradeRepository grades;
	private final SpecialiteRepository specialites;
	private final Acces acces;

	public NomenclatureController(GradeRepository grades, SpecialiteRepository specialites, Acces acces) {
		this.acces = acces;
		this.grades = grades;
		this.specialites = specialites;
	}

	@GetMapping("/grades")
	public List<GradeReponse> grades() {
		return grades.findAll(Sort.by("code")).stream().map(GradeReponse::de).toList();
	}

	@PostMapping("/grades")
	@ResponseStatus(HttpStatus.CREATED)
	public GradeReponse creerGrade(@Valid @RequestBody GradeRequete r) {
		acces.exigerAdminGlobal();
		if (grades.existsByCode(r.code())) {
			throw MetierException.conflit("DOUBLON", "Grade déjà existant : " + r.code());
		}
		return GradeReponse.de(grades.save(new Grade(r.code(), r.libelle())));
	}

	@GetMapping("/specialites")
	public List<SpecialiteReponse> specialites() {
		return specialites.findAll(Sort.by("libelle")).stream().map(SpecialiteReponse::de).toList();
	}

	@PostMapping("/specialites")
	@ResponseStatus(HttpStatus.CREATED)
	public SpecialiteReponse creerSpecialite(@Valid @RequestBody SpecialiteRequete r) {
		acces.exiger(acces.estAdminGlobal() || acces.a("ADMIN_FACULTE"));
		if (specialites.existsByLibelleIgnoreCase(r.libelle().trim())) {
			throw MetierException.conflit("DOUBLON", "Spécialité déjà existante : " + r.libelle());
		}
		return SpecialiteReponse.de(specialites.save(new Specialite(r.libelle().trim())));
	}
}

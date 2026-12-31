package com.isga.smartfaculty.filiere.service;

import static java.util.stream.Collectors.groupingBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.filiere.depot.DepartementRepository;
import com.isga.smartfaculty.filiere.depot.FiliereRepository;
import com.isga.smartfaculty.filiere.depot.ModuleAcademiqueRepository;
import com.isga.smartfaculty.filiere.depot.SemestreRepository;
import com.isga.smartfaculty.filiere.domaine.Faculte;
import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;
import com.isga.smartfaculty.filiere.domaine.Semestre;
import com.isga.smartfaculty.filiere.web.Dtos.Noeud;

/** Construit l'arbre complet d'une faculté : une requête par niveau, puis assemblage en mémoire. */
@Service
@Transactional(readOnly = true)
public class ArborescenceService {

	private final FaculteService facultes;
	private final DepartementRepository departements;
	private final FiliereRepository filieres;
	private final SemestreRepository semestres;
	private final ModuleAcademiqueRepository modules;

	public ArborescenceService(FaculteService facultes, DepartementRepository departements, FiliereRepository filieres,
			SemestreRepository semestres, ModuleAcademiqueRepository modules) {
		this.facultes = facultes;
		this.departements = departements;
		this.filieres = filieres;
		this.semestres = semestres;
		this.modules = modules;
	}

	public Noeud construire(UUID faculteId) {
		Faculte faculte = facultes.trouver(faculteId);
		Map<UUID, List<ModuleAcademique>> parSemestre = modules
				.findBySemestreFiliereDepartementFaculteIdOrderByCode(faculteId).stream()
				.collect(groupingBy(m -> m.getSemestre().getId()));
		Map<UUID, List<Semestre>> parFiliere = semestres.findByFiliereDepartementFaculteIdOrderByNumero(faculteId)
				.stream().collect(groupingBy(s -> s.getFiliere().getId()));
		Map<UUID, List<Filiere>> parDepartement = filieres.findByDepartementFaculteIdOrderByCode(faculteId).stream()
				.collect(groupingBy(f -> f.getDepartement().getId()));

		List<Noeud> enfants = departements.findByFaculteIdOrderByCode(faculteId).stream()
				.map(d -> new Noeud(d.getId(), "DEPARTEMENT", d.getCode(), d.getNom(), d.getStatut(),
						parDepartement.getOrDefault(d.getId(), List.of()).stream()
								.map(f -> filiere(f, parFiliere, parSemestre)).toList()))
				.toList();
		return new Noeud(faculte.getId(), "FACULTE", faculte.getCode(), faculte.getNom(), faculte.getStatut(), enfants);
	}

	private Noeud filiere(Filiere f, Map<UUID, List<Semestre>> parFiliere,
			Map<UUID, List<ModuleAcademique>> parSemestre) {
		List<Noeud> enfants = parFiliere.getOrDefault(f.getId(), List.of()).stream()
				.map(s -> new Noeud(s.getId(), "SEMESTRE", "S" + s.getNumero(), s.getIntitule(), s.getStatut(),
						parSemestre.getOrDefault(s.getId(), List.of()).stream()
								.map(m -> new Noeud(m.getId(), "MODULE", m.getCode(), m.getIntitule(), m.getStatut(),
										List.of()))
								.toList()))
				.toList();
		return new Noeud(f.getId(), "FILIERE", f.getCode(), f.getIntitule(), f.getStatut(), enfants);
	}
}

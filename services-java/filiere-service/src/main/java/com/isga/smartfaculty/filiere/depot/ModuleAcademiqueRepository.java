package com.isga.smartfaculty.filiere.depot;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.isga.smartfaculty.filiere.domaine.ModuleAcademique;
import com.isga.smartfaculty.filiere.domaine.Statut;

public interface ModuleAcademiqueRepository extends JpaRepository<ModuleAcademique, UUID>, JpaSpecificationExecutor<ModuleAcademique> {

	// Charge toute la chaîne des parents en une requête (évite le problème N+1)
	@Override
	@EntityGraph(attributePaths = "semestre.filiere.departement.faculte")
	Page<ModuleAcademique> findAll(Specification<ModuleAcademique> spec, Pageable pageable);

	@Override
	@EntityGraph(attributePaths = "semestre.filiere.departement.faculte")
	Optional<ModuleAcademique> findById(UUID id);

	boolean existsBySemestreIdAndCode(UUID semestreId, String code);

	boolean existsBySemestreIdAndCodeAndIdNot(UUID semestreId, String code, UUID id);

	boolean existsBySemestreIdAndStatut(UUID semestreId, Statut statut);

	List<ModuleAcademique> findBySemestreFiliereDepartementFaculteIdOrderByCode(UUID faculteId);
}

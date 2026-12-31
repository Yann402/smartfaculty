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

import com.isga.smartfaculty.filiere.domaine.Filiere;
import com.isga.smartfaculty.filiere.domaine.Statut;

public interface FiliereRepository extends JpaRepository<Filiere, UUID>, JpaSpecificationExecutor<Filiere> {

	// Charge toute la chaîne des parents en une requête (évite le problème N+1)
	@Override
	@EntityGraph(attributePaths = "departement.faculte")
	Page<Filiere> findAll(Specification<Filiere> spec, Pageable pageable);

	@Override
	@EntityGraph(attributePaths = "departement.faculte")
	Optional<Filiere> findById(UUID id);

	boolean existsByDepartementIdAndCode(UUID departementId, String code);

	boolean existsByDepartementIdAndCodeAndIdNot(UUID departementId, String code, UUID id);

	boolean existsByDepartementIdAndStatut(UUID departementId, Statut statut);

	List<Filiere> findByDepartementFaculteIdOrderByCode(UUID faculteId);
}

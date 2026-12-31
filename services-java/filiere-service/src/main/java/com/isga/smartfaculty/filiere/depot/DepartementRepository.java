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

import com.isga.smartfaculty.filiere.domaine.Departement;
import com.isga.smartfaculty.filiere.domaine.Statut;

public interface DepartementRepository extends JpaRepository<Departement, UUID>, JpaSpecificationExecutor<Departement> {

	// Charge toute la chaîne des parents en une requête (évite le problème N+1)
	@Override
	@EntityGraph(attributePaths = "faculte")
	Page<Departement> findAll(Specification<Departement> spec, Pageable pageable);

	@Override
	@EntityGraph(attributePaths = "faculte")
	Optional<Departement> findById(UUID id);

	boolean existsByFaculteIdAndCode(UUID faculteId, String code);

	boolean existsByFaculteIdAndCodeAndIdNot(UUID faculteId, String code, UUID id);

	boolean existsByFaculteIdAndStatut(UUID faculteId, Statut statut);

	List<Departement> findByFaculteIdOrderByCode(UUID faculteId);
}

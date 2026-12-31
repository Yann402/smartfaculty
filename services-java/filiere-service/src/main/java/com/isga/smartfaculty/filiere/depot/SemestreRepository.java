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

import com.isga.smartfaculty.filiere.domaine.Semestre;
import com.isga.smartfaculty.filiere.domaine.Statut;

public interface SemestreRepository extends JpaRepository<Semestre, UUID>, JpaSpecificationExecutor<Semestre> {

	// Charge toute la chaîne des parents en une requête (évite le problème N+1)
	@Override
	@EntityGraph(attributePaths = "filiere.departement.faculte")
	Page<Semestre> findAll(Specification<Semestre> spec, Pageable pageable);

	@Override
	@EntityGraph(attributePaths = "filiere.departement.faculte")
	Optional<Semestre> findById(UUID id);

	boolean existsByFiliereIdAndNumero(UUID filiereId, int numero);

	boolean existsByFiliereIdAndNumeroAndIdNot(UUID filiereId, int numero, UUID id);

	boolean existsByFiliereIdAndStatut(UUID filiereId, Statut statut);

	List<Semestre> findByFiliereIdOrderByNumero(UUID filiereId);

	List<Semestre> findByFiliereDepartementFaculteIdOrderByNumero(UUID faculteId);
}

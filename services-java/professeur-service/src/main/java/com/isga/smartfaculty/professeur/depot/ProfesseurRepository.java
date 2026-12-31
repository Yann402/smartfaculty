package com.isga.smartfaculty.professeur.depot;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.isga.smartfaculty.professeur.domaine.Professeur;

public interface ProfesseurRepository extends JpaRepository<Professeur, UUID>, JpaSpecificationExecutor<Professeur> {

	@Override
	@EntityGraph(attributePaths = "grade")
	Page<Professeur> findAll(Specification<Professeur> spec, Pageable pageable);

	boolean existsByMatricule(String matricule);

	boolean existsByEmailProfessionnel(String email);

	boolean existsByEmailProfessionnelAndIdNot(String email, UUID id);
}

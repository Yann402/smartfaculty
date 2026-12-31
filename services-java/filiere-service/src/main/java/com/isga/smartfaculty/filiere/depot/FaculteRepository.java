package com.isga.smartfaculty.filiere.depot;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.isga.smartfaculty.filiere.domaine.Faculte;

public interface FaculteRepository extends JpaRepository<Faculte, UUID>, JpaSpecificationExecutor<Faculte> {

	boolean existsByCodeAndIdNot(String code, UUID id);

	boolean existsByCode(String code);
}

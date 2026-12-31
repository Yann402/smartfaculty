package com.isga.smartfaculty.professeur.depot;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.isga.smartfaculty.professeur.domaine.Grade;

public interface GradeRepository extends JpaRepository<Grade, UUID> {

	boolean existsByCode(String code);
}

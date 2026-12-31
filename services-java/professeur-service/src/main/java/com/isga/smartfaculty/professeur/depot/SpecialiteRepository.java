package com.isga.smartfaculty.professeur.depot;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.isga.smartfaculty.professeur.domaine.Specialite;

public interface SpecialiteRepository extends JpaRepository<Specialite, UUID> {

	boolean existsByLibelleIgnoreCase(String libelle);
}

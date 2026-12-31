package com.isga.smartfaculty.security.compte;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CompteRepository extends JpaRepository<Compte, UUID> {

	Optional<Compte> findByNomUtilisateur(String nomUtilisateur);

	boolean existsByNomUtilisateur(String nomUtilisateur);

	boolean existsByEmail(String email);

	boolean existsByEmailAndIdNot(String email, UUID id);

	@Query("select c from Compte c where exists (select 1 from Compte x join x.facultes f where x = c and f in :facultes)")
	Page<Compte> desFacultes(Set<UUID> facultes, Pageable page);
}

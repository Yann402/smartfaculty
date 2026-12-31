package com.isga.smartfaculty.enseignement.feign;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "professeur-service")
public interface ProfesseurClient {

	@GetMapping("/api/professeurs/{id}")
	ProfesseurDTO findById(@PathVariable("id") UUID id);

	/** Uniquement les champs utiles au contrôle : ni nom ni email. */
	record ProfesseurDTO(UUID id, String statut, List<AffiliationDTO> affiliations) {
	}

	record AffiliationDTO(UUID faculteId, LocalDate dateDebut, LocalDate dateFin) {
	}
}

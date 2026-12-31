package com.isga.smartfaculty.enseignement.domaine;

import java.util.UUID;

/** Ce que ce service a besoin de savoir d'un module, quelle que soit la source (Feign ou projection Kafka). */
public record ModuleReference(UUID id, UUID semestreId, UUID filiereId, UUID faculteId, boolean actif) {
}

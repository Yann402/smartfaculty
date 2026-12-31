package com.isga.smartfaculty.enseignement.domaine;

import java.util.UUID;

/**
 * Port vers les données des autres services. Le métier ne connaît que cette interface :
 * V1 la réalise avec OpenFeign, V2 avec des projections locales alimentées par Kafka.
 * Les deux implémentations lèvent 404 si l'élément n'existe pas et 503 si on ne peut pas savoir.
 */
public interface ReferentielPort {

	ModuleReference module(UUID id);

	ProfesseurReference professeur(UUID id);
}

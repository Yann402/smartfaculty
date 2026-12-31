package com.isga.smartfaculty.enseignement.evenements;

import java.time.Instant;
import java.util.UUID;

/**
 * Enveloppe commune à tous les événements (contrat : contracts/asyncapi.yaml).
 * Le payload contient l'état complet utile aux consommateurs, pas seulement la différence.
 */
public record Evenement<T>(UUID eventId, String eventType, int schemaVersion, UUID aggregateId, long aggregateVersion,
		Instant occurredAt, String correlationId, T payload) {

	public static final int VERSION_SCHEMA = 1;
}

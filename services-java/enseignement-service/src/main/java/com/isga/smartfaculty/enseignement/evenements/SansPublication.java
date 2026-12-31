package com.isga.smartfaculty.enseignement.evenements;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** V1 (OpenFeign) : aucun événement. */
@Component
@Profile("!kafka")
class SansPublication implements Publication {

	@Override
	public void publier(String topic, String type, UUID agregat, long version, Object payload) {
		// volontairement vide
	}
}

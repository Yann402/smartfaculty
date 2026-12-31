package com.isga.smartfaculty.enseignement.evenements;

import java.util.UUID;

/** Port de publication. En V1 il ne fait rien ; en V2 il écrit dans l'outbox. Le métier ne voit pas la différence. */
public interface Publication {

	/** À appeler dans la transaction métier. */
	void publier(String topic, String type, UUID agregat, long version, Object payload);
}

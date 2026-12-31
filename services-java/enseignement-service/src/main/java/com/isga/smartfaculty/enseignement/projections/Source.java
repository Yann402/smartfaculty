package com.isga.smartfaculty.enseignement.projections;

/** Les deux flux consommés. Les noms de table sont des constantes, jamais une entrée utilisateur. */
enum Source {

	MODULES("module.events", "projection_module"), PROFESSEURS("professeur.events", "projection_professeur");

	private final String topic;
	private final String table;

	Source(String topic, String table) {
		this.topic = topic;
		this.table = table;
	}

	String topic() {
		return topic;
	}

	String table() {
		return table;
	}

	/** Topic des messages en échec, propre à ce consommateur. */
	String dlt() {
		return topic + ".enseignement.dlt";
	}

	static Source duTopic(String topic) {
		for (Source s : values()) {
			if (s.topic.equals(topic)) {
				return s;
			}
		}
		throw new IllegalArgumentException("Topic inattendu : " + topic);
	}
}

package com.isga.smartfaculty.enseignement.commun;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;

/** Champs communs. L'UUID est unique partout : un autre service peut le référencer sans clé étrangère. */
@MappedSuperclass
public abstract class EntiteBase {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	/** Verrou optimiste ; servira aussi de version d'agrégat dans les événements Kafka (V2). */
	@Version
	private long version;

	@Column(name = "cree_le", nullable = false, updatable = false)
	private Instant creeLe;

	@Column(name = "modifie_le", nullable = false)
	private Instant modifieLe;

	@PrePersist
	void avantCreation() {
		creeLe = Instant.now();
		modifieLe = creeLe;
	}

	@PreUpdate
	void avantModification() {
		modifieLe = Instant.now();
	}

	/** Force une nouvelle version quand seule une donnée rattachée (ex. affiliation) a changé. */
	protected void marquerModifie() {
		modifieLe = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreeLe() {
		return creeLe;
	}

	public Instant getModifieLe() {
		return modifieLe;
	}
}

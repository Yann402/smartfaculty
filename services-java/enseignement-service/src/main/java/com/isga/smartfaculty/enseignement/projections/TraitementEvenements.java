package com.isga.smartfaculty.enseignement.projections;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isga.smartfaculty.enseignement.depot.EnseignementRepository;
import com.isga.smartfaculty.enseignement.domaine.Enseignement;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.evenements.Evenement;
import com.isga.smartfaculty.enseignement.evenements.EnseignementPayload;
import com.isga.smartfaculty.enseignement.evenements.KafkaConfig;
import com.isga.smartfaculty.enseignement.evenements.Publication;
import com.isga.smartfaculty.enseignement.projections.Projections.ModulePayload;
import com.isga.smartfaculty.enseignement.projections.Projections.ProfesseurPayload;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Traite un événement dans une seule transaction : réception (inbox), projection, affectations à réexaminer.
 * Rejouer le même message n'a donc aucun effet supplémentaire.
 */
@Service
@Profile("kafka")
public class TraitementEvenements {

	private static final Logger log = LoggerFactory.getLogger(TraitementEvenements.class);

	private final Projections projections;
	private final EnseignementRepository enseignements;
	private final Publication publication;
	private final JsonMapper json;
	private final Counter doublons;
	private final Counter perimes;
	private final Counter aReexaminer;

	TraitementEvenements(Projections projections, EnseignementRepository enseignements, Publication publication,
			JsonMapper json, MeterRegistry metriques) {
		this.projections = projections;
		this.enseignements = enseignements;
		this.publication = publication;
		this.json = json;
		this.doublons = metriques.counter("smartfaculty.evenements.doublons");
		this.perimes = metriques.counter("smartfaculty.evenements.perimes");
		this.aReexaminer = metriques.counter("smartfaculty.affectations.a.reexaminer");
	}

	@Transactional
	public void traiter(Source source, String message) {
		switch (source) {
		case MODULES -> {
			Evenement<ModulePayload> e = json.readValue(message, new TypeReference<Evenement<ModulePayload>>() {
			});
			if (accepter(e) && appliquee(projections.appliquerModule(e), e)) {
				reexaminer(enseignements.findByStatutAndModuleId(StatutEnseignement.ACTIVE, e.aggregateId()));
			}
		}
		case PROFESSEURS -> {
			Evenement<ProfesseurPayload> e = json.readValue(message, new TypeReference<Evenement<ProfesseurPayload>>() {
			});
			if (accepter(e) && appliquee(projections.appliquerProfesseur(e), e)) {
				reexaminer(enseignements.findByStatutAndProfesseurId(StatutEnseignement.ACTIVE, e.aggregateId()));
			}
		}
		}
	}

	/**
	 * Réconciliation : rattrape le cas où une désactivation a été reçue pendant qu'une affectation était en cours
	 * d'enregistrement.
	 */
	@Transactional
	public int reconcilier() {
		return reexaminer(enseignements.findByStatut(StatutEnseignement.ACTIVE));
	}

	private boolean accepter(Evenement<?> e) {
		if (e.eventId() == null || e.aggregateId() == null || e.payload() == null || e.occurredAt() == null) {
			throw new MessageInvalideException("Champ obligatoire absent");
		}
		if (e.schemaVersion() != Evenement.VERSION_SCHEMA) {
			throw new MessageInvalideException("Version de schéma non prise en charge : " + e.schemaVersion());
		}
		if (!projections.enregistrerReception(e.eventId())) {
			doublons.increment();
			log.debug("Événement {} déjà traité, ignoré", e.eventId());
			return false;
		}
		return true;
	}

	private boolean appliquee(boolean appliquee, Evenement<?> e) {
		if (!appliquee) {
			perimes.increment();
			log.debug("Événement {} périmé (version {}), ignoré", e.eventId(), e.aggregateVersion());
		}
		return appliquee;
	}

	private int reexaminer(List<Enseignement> concernes) {
		int n = 0;
		for (Enseignement e : concernes) {
			var module = projections.module(e.getModuleId());
			var professeur = projections.professeur(e.getProfesseurId());
			// Projection incomplète : on ne peut pas conclure, on ne touche à rien
			if (module.isPresent() && professeur.isPresent() && e.reexaminer(module.get(), professeur.get())) {
				enseignements.saveAndFlush(e);
				publication.publier(KafkaConfig.TOPIC, EnseignementPayload.type(e), e.getId(), e.getVersion(),
						EnseignementPayload.de(e));
				aReexaminer.increment();
				log.warn("ALERTE ADMINISTRATEUR : affectation {} à réexaminer ({})", e.getId(), e.getMotifReexamen());
				n++;
			}
		}
		return n;
	}

	/** Erreur permanente : réessayer ne servirait à rien, le message part directement dans le Dead Letter Topic. */
	public static class MessageInvalideException extends RuntimeException {

		public MessageInvalideException(String message) {
			super(message);
		}
	}
}

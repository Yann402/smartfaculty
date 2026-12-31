package com.isga.smartfaculty.enseignement.commun;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

import io.micrometer.observation.ObservationPredicate;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;

/** Traces OpenTelemetry. Elles ne sont envoyées que si une adresse de collecte est configurée. */
@Configuration
class TracesConfig {

	/** Le correlationId d'une réponse ou d'une erreur suffit alors à retrouver toutes ses traces. */
	@Bean
	SpanProcessor correlationDansLesTraces() {
		return new SpanProcessor() {
			@Override
			public void onStart(Context parent, ReadWriteSpan span) {
				String id = MDC.get(CorrelationFilter.CLE_MDC);
				if (id != null) {
					span.setAttribute(CorrelationFilter.CLE_MDC, id);
				}
			}

			@Override
			public boolean isStartRequired() {
				return true;
			}

			@Override
			public void onEnd(ReadableSpan span) {
			}

			@Override
			public boolean isEndRequired() {
				return false;
			}
		};
	}

	/** Contrôles de santé, tâches répétées et filtres de sécurité noieraient les vraies requêtes. */
	@Bean
	ObservationPredicate sansBruitTechnique() {
		return (nom, contexte) -> !nom.startsWith("tasks.scheduled") && !nom.startsWith("spring.security")
				&& !(contexte instanceof ServerRequestObservationContext s
				&& s.getCarrier() != null && s.getCarrier().getRequestURI().startsWith("/actuator"));
	}
}

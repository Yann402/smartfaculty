package com.isga.smartfaculty.enseignement.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.isga.smartfaculty.enseignement.commun.MetierException;
import com.isga.smartfaculty.enseignement.domaine.ProfesseurReference.Rattachement;

/** Règles métier pures : ni Spring, ni base, ni réseau. */
class EnseignementTest {

	private final UUID faculte = UUID.randomUUID();
	private final AnneeUniversitaire annee = new AnneeUniversitaire("2026-2027");

	@Test
	void affectationValide() {
		assertThat(affecter(module(true), prof(true, faculte, null)).getStatut()).isEqualTo(StatutEnseignement.ACTIVE);
	}

	@Test
	void professeurInactif_refuse() {
		refus("PROFESSEUR_INACTIF", module(true), prof(false, faculte, null));
	}

	@Test
	void moduleArchive_refuse() {
		refus("MODULE_INACTIF", module(false), prof(true, faculte, null));
	}

	@Test
	void professeurDUneAutreFaculte_refuse() {
		refus("PERIMETRE_INCOMPATIBLE", module(true), prof(true, UUID.randomUUID(), null));
	}

	@Test
	void affiliationTermineeAvantLAnnee_refuse() {
		refus("PERIMETRE_INCOMPATIBLE", module(true), prof(true, faculte, LocalDate.of(2026, 8, 31)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "2026", "2026-2028", "2027-2026", "abcd-efgh", "" })
	void anneeInvalide_refusee(String valeur) {
		assertThatThrownBy(() -> new AnneeUniversitaire(valeur)).isInstanceOf(MetierException.class);
	}

	private void refus(String code, ModuleReference m, ProfesseurReference p) {
		assertThatThrownBy(() -> affecter(m, p)).isInstanceOfSatisfying(MetierException.class,
				ex -> assertThat(ex.getCode()).isEqualTo(code));
	}

	private Enseignement affecter(ModuleReference m, ProfesseurReference p) {
		return Enseignement.affecter(m, p, annee, TypeEnseignement.COURS, null, 24);
	}

	private ModuleReference module(boolean actif) {
		return new ModuleReference(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), faculte, actif);
	}

	private ProfesseurReference prof(boolean actif, UUID fac, LocalDate fin) {
		return new ProfesseurReference(UUID.randomUUID(), actif,
				List.of(new Rattachement(fac, LocalDate.of(2020, 9, 1), fin)));
	}
}

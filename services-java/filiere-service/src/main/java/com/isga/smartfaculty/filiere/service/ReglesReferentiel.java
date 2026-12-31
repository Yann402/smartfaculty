package com.isga.smartfaculty.filiere.service;

import com.isga.smartfaculty.filiere.commun.MetierException;
import com.isga.smartfaculty.filiere.domaine.ElementAcademique;
import com.isga.smartfaculty.filiere.domaine.Statut;

/** Règles communes aux cinq niveaux, écrites une seule fois. */
final class ReglesReferentiel {

	private ReglesReferentiel() {
	}

	static void exigerParentActif(ElementAcademique parent) {
		if (parent != null && !parent.estActif()) {
			throw MetierException.conflit("PARENT_ARCHIVE", "L'élément de rattachement est archivé.");
		}
	}

	static void refuserDoublon(boolean existe, String cle) {
		if (existe) {
			throw MetierException.conflit("DOUBLON", "Cette valeur est déjà utilisée à ce niveau : " + cle);
		}
	}

	/** On archive du bas vers le haut, et on réactive du haut vers le bas. */
	static void changerStatut(ElementAcademique element, Statut nouveau, boolean aDesEnfantsActifs) {
		if (nouveau == Statut.ARCHIVE && aDesEnfantsActifs) {
			throw MetierException.conflit("ENFANTS_ACTIFS", "Archivez d'abord les éléments actifs rattachés.");
		}
		if (nouveau == Statut.ACTIF) {
			exigerParentActif(element.parent());
		}
		element.setStatut(nouveau);
	}
}

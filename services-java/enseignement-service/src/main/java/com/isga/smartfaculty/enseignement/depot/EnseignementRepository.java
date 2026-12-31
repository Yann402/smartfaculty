package com.isga.smartfaculty.enseignement.depot;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.isga.smartfaculty.enseignement.domaine.Enseignement;
import com.isga.smartfaculty.enseignement.domaine.StatutEnseignement;
import com.isga.smartfaculty.enseignement.domaine.TypeEnseignement;

public interface EnseignementRepository extends JpaRepository<Enseignement, UUID>, JpaSpecificationExecutor<Enseignement> {

	interface TotalParType {
		TypeEnseignement getType();

		long getHeures();
	}

	List<Enseignement> findByStatutAndModuleId(StatutEnseignement statut, UUID moduleId);

	List<Enseignement> findByStatutAndProfesseurId(StatutEnseignement statut, UUID professeurId);

	List<Enseignement> findByStatut(StatutEnseignement statut);

	@Query("""
			select e.type as type, sum(e.volumeHoraire) as heures from Enseignement e
			where e.professeurId = :professeurId and e.anneeUniversitaire = :annee and e.statut = ACTIVE
			  and (:toutes = true or e.faculteId in :facultes)
			group by e.type""")
	List<TotalParType> totaux(UUID professeurId, String annee, boolean toutes, Set<UUID> facultes);

	@Query("""
			select count(e) > 0 from Enseignement e
			where e.moduleId = :moduleId and e.professeurId = :professeurId and e.anneeUniversitaire = :annee
			  and e.type = :type and coalesce(e.groupe, '') = :groupe and e.statut <> ANNULEE and e.id <> :sauf""")
	boolean doublonExiste(UUID moduleId, UUID professeurId, String annee, TypeEnseignement type, String groupe, UUID sauf);
}

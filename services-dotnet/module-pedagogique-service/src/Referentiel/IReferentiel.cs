namespace SmartFaculty.Pedagogique.Referentiel;

public record ModuleInfo(Guid ModuleId, string Intitule, Guid FiliereId, Guid FaculteId, bool Actif);

/// <summary>
/// Port vers les services Java. V1 : appels HTTP. V2 : projections alimentées par Kafka.
/// Lève 404 si l'élément n'existe pas et 503 si on ne peut pas savoir.
/// </summary>
public interface IReferentiel
{
    Task<ModuleInfo> Module(Guid moduleId, CancellationToken ct);

    /// <summary>Le professeur a-t-il une affectation active sur ce module ?</summary>
    Task<bool> EstAffecte(Guid professeurId, Guid moduleId, CancellationToken ct);
}

/// <summary>Port vers ai-service.</summary>
public interface IServiceIa
{
    Task Demander(Donnees.DemandeGeneration demande, object parametres, CancellationToken ct);

    /// <summary>Met la demande à jour si le résultat est disponible (utile en V1 ; en V2 il arrive par Kafka).</summary>
    Task Actualiser(Donnees.DemandeGeneration demande, CancellationToken ct);
}

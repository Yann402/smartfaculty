using System.ComponentModel.DataAnnotations;
using System.Text.Json;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Donnees;
using SmartFaculty.Ia.Evenements;

namespace SmartFaculty.Ia.Generation;

/// <summary>V2 : transforme un événement ContentGenerationRequested en tâche.</summary>
public class TraitementDemandes(GenerationService service, BaseDonnees db, IPublication publication) : ITraitement
{
    private record Demande(TypeGeneration Type, string ModelId, string DemandeurId, Guid? CibleId, Parametres Parametres);

    public IReadOnlyCollection<string> Topics => ["ai.requests"];

    public async Task Traiter(string topic, Evenement e, CancellationToken arret)
    {
        if (e.EventType != "ContentGenerationRequested")
        {
            throw new MessageInvalideException("Type inattendu : " + e.EventType);
        }
        var d = e.Payload.Deserialize<Demande>(Hebergement.Json) ?? throw new MessageInvalideException("Payload vide");
        try
        {
            await service.Creer(e.AggregateId, d.DemandeurId, new DemandeGeneration(d.Type, d.ModelId, d.CibleId, d.Parametres), null, arret);
        }
        catch (Exception ex) when (ex is MetierException or ValidationException)
        {
            // Refus normal (quota, modèle indisponible) : le demandeur doit le savoir, ce n'est pas un message à mettre au DLT
            var refuse = new GenerationJob
            {
                Id = e.AggregateId, CorrelationId = Correlation.Courant, DemandeurId = d.DemandeurId, CibleId = d.CibleId, Type = d.Type,
                ModeleId = d.ModelId, Parametres = "{}", Statut = StatutJob.FAILED, TermineLe = DateTimeOffset.UtcNow,
                ErreurCode = (ex as MetierException)?.Code ?? "ENTREE_INVALIDE", ErreurMessage = ex.Message
            };
            db.Jobs.Add(refuse);
            Executeur.Annoncer(refuse, publication);
        }
    }
}

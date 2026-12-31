import { useNavigate } from 'react-router'
import { useModules } from '../../api/annuaire'
import { useEcriture, useLecture, usePage } from '../../api/requetes'
import type { Enseignement, EspacePedagogique } from '../../api/types'
import { useSession } from '../../session/session'
import { Bouton, BoutonLien } from '../../ui/Bouton'
import { Donnees, Vide } from '../../ui/Etats'
import { heures } from '../../ui/format'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'
import { ChargeHoraire } from '../ChargeHoraire'

const TYPES = { COURS: 'Cours', TD: 'TD', TP: 'TP' }

/** Point de départ de l'enseignant : ses modules, puis l'espace où il en écrit le contenu. */
export function MesEnseignements() {
  const session = useSession()!
  const enseignements = usePage<Enseignement>('/api/enseignements', { professeurId: session.professeurId, size: 100, sort: 'creeLe,desc' })
  const espaces = useLecture<EspacePedagogique[]>('/api/modules-pedagogiques')
  const { nomModule } = useModules()

  return (
    <Page titre="Mes enseignements">
      <Donnees requete={enseignements}>
        {(page) => {
          const actifs = page.contenu.filter((e) => e.statut !== 'ANNULEE')
          const parModule = Map.groupBy(actifs, (e) => e.moduleId)
          if (parModule.size === 0) {
            return (
              <Vide titre="Aucun module ne vous est affecté.">
                <p>Le coordinateur de votre filière peut vous en affecter un.</p>
              </Vide>
            )
          }
          return (
            <ul className="registre registre-aere">
              {[...parModule].map(([moduleId, liste]) => {
                const espace = espaces.data?.find((e) => e.moduleId === moduleId)
                return (
                  <li key={moduleId}>
                    <span className="registre-principal">
                      <strong className="grand">{nomModule(moduleId)}</strong>
                      {liste.map((e) => (
                        <span key={e.id} className="discret">
                          {TYPES[e.type]}, {e.groupe ? `groupe ${e.groupe}` : 'toute la promotion'}, {heures(e.volumeHoraire)}, {e.anneeUniversitaire}
                          {e.statut === 'A_REEXAMINER' && ' : à réexaminer par votre coordinateur'}
                        </span>
                      ))}
                    </span>
                    {espace && <Statut valeur={espace.statut} />}
                    <span className="registre-actions">
                      {espace ? (
                        <BoutonLien to={`/espaces/${espace.id}`}>Ouvrir l’espace</BoutonLien>
                      ) : (
                        espaces.isSuccess && <CreerEspace moduleId={moduleId} />
                      )}
                    </span>
                  </li>
                )
              })}
            </ul>
          )
        }}
      </Donnees>
      <h2>Charge horaire</h2>
      <ChargeHoraire professeurId={session.professeurId!} />
    </Page>
  )
}

function CreerEspace({ moduleId }: { moduleId: string }) {
  const naviguer = useNavigate()
  const creation = useEcriture<EspacePedagogique>()
  return (
    <Bouton
      variante="encre"
      enCours={creation.isPending}
      onClick={() =>
        creation.mutate(
          { methode: 'POST', chemin: '/api/modules-pedagogiques', corps: { moduleId } },
          { onSuccess: (e) => void naviguer(`/espaces/${e.id}`) },
        )
      }
    >
      Préparer le cours
    </Bouton>
  )
}

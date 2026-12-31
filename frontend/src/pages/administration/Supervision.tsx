import { useEcriture, useLecture } from '../../api/requetes'
import type { Projection } from '../../api/types'
import { ErreurApi } from '../../api/client'
import { Bouton } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees } from '../../ui/Etats'
import { depuis } from '../../ui/format'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

interface Circuit {
  state: 'CLOSED' | 'OPEN' | 'HALF_OPEN'
  bufferedCalls: number
  failedCalls: number
  notPermittedCalls: number
}

const ETATS = { CLOSED: ['ACTIF', 'Fermé, tout passe'], OPEN: ['A_REEXAMINER', 'Ouvert, appels bloqués'], HALF_OPEN: ['EN_ATTENTE', 'À l’essai'] } as const

const SOURCES: Record<string, string> = { 'module.events': 'Modules', 'professeur.events': 'Professeurs' }

const TOUTES_LES_5_S = () => 5_000

/** N'affiche que ce qui sert dans la version démarrée : circuits en V1, copies locales en V2. */
export function Supervision() {
  const projections = useLecture<Projection[]>('/api/enseignements/projections', { suivre: (d) => d !== undefined && 5_000 })
  // En version 1, cette adresse n'existe pas
  const version1 = projections.error instanceof ErreurApi && [400, 404].includes(projections.error.statut)
  return (
    <Page titre="Supervision" note={version1 ? 'Version 1, appels directs' : projections.data && 'Version 2, événements Kafka'}>
      {version1 ? (
        <>
          <h2>Circuits vers les autres services</h2>
          <Circuits />
        </>
      ) : (
        <Donnees requete={projections}>{(sources) => <Projections sources={sources} />}</Donnees>
      )}
    </Page>
  )
}

function Circuits() {
  const requete = useLecture<{ circuitBreakers: Record<string, Circuit> }>('/supervision/circuits', { suivre: TOUTES_LES_5_S })
  return (
    <Donnees requete={requete}>
      {({ circuitBreakers }) =>
        Object.keys(circuitBreakers).length === 0 ? (
          <p>Aucun appel n’a encore été fait.</p>
        ) : (
          <div className="defile">
            <table>
              <thead>
                <tr>
                  <th>Service</th>
                  <th>État</th>
                  <th className="nombre">Derniers appels</th>
                  <th className="nombre">En échec</th>
                  <th className="nombre">Bloqués</th>
                </tr>
              </thead>
              <tbody>
                {Object.entries(circuitBreakers).map(([nom, c]) => (
                  <tr key={nom}>
                    <td>
                      <strong>{nom}</strong>
                    </td>
                    <td>
                      <Statut valeur={ETATS[c.state]?.[0] ?? c.state} libelle={ETATS[c.state]?.[1]} />
                    </td>
                    <td className="nombre">{c.bufferedCalls}</td>
                    <td className="nombre">{c.failedCalls}</td>
                    <td className="nombre">{c.notPermittedCalls}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      }
    </Donnees>
  )
}

function Projections({ sources }: { sources: Projection[] }) {
  const action = useEcriture()
  return (
    <>
      <h2>Copies locales des autres services</h2>
      <div className="defile">
        <table>
          <thead>
            <tr>
              <th>Source</th>
              <th className="nombre">Éléments copiés</th>
              <th className="nombre">Messages en retard</th>
              <th className="nombre">En échec</th>
              <th>Dernière mise à jour</th>
            </tr>
          </thead>
          <tbody>
            {sources.map((s) => (
              <tr key={s.topic}>
                <td>
                  <strong>{SOURCES[s.topic] ?? s.topic}</strong>
                </td>
                <td className="nombre">{s.elements}</td>
                <td className="nombre">{s.retard}</td>
                <td className="nombre">{s.enEchec}</td>
                <td>{s.derniereMiseAJour ? depuis(s.derniereMiseAJour) : 'Jamais'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="actions">
        <Bouton onClick={() => action.mutate({ methode: 'POST', chemin: '/api/enseignements/projections/reconciliation', succes: 'Comparaison avec les sources terminée' })}>
          Comparer avec les sources
        </Bouton>
        {sources.some((x) => x.enEchec > 0) && (
          <Bouton onClick={() => action.mutate({ methode: 'POST', chemin: '/api/enseignements/projections/rejeu-echecs', succes: 'Messages en échec rejoués' })}>
            Rejouer les échecs
          </Bouton>
        )}
        <Confirmation
          declencheur={<Bouton>Reconstruire</Bouton>}
          titre="Reconstruire les copies locales ?"
          consequence="Les copies sont vidées puis relues depuis Kafka. Pendant ce temps, les nouvelles affectations sont refusées."
          action="Reconstruire"
          ecriture={{ methode: 'POST', chemin: '/api/enseignements/projections/reconstruction', succes: 'Reconstruction lancée' }}
        />
      </div>
    </>
  )
}

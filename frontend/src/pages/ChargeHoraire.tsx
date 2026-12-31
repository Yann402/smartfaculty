import { useId, useState } from 'react'
import { adresse, useLecture } from '../api/requetes'
import type { Charge } from '../api/types'
import { Donnees } from '../ui/Etats'
import { anneeCourante, anneesProposees, heures } from '../ui/format'

const PARTS = [
  { cle: 'cours', libelle: 'Cours' },
  { cle: 'td', libelle: 'TD' },
  { cle: 'tp', libelle: 'TP' },
] as const

export function ChargeHoraire({ professeurId }: { professeurId: string }) {
  const id = useId()
  const [annee, setAnnee] = useState(anneeCourante)
  const requete = useLecture<Charge>(adresse('/api/enseignements/charges', { professeurId, annee }))
  return (
    <div className="charge">
      <div className="filtre">
        <label htmlFor={id}>Année</label>
        <select id={id} value={annee} onChange={(e) => setAnnee(e.target.value)}>
          {anneesProposees().map((a) => (
            <option key={a.value}>{a.value}</option>
          ))}
        </select>
      </div>
      <Donnees requete={requete} lignes={2}>
        {(c) => (
          <div className="charge-detail">
            <p>
              <strong>{heures(c.total)}</strong> au total
            </p>
            {c.total > 0 && (
              <div className="charge-barre" aria-hidden>
                {PARTS.map((p) => (
                  <span key={p.cle} data-type={p.cle} style={{ flexGrow: c[p.cle] }} />
                ))}
              </div>
            )}
            <ul>
              {PARTS.map((p) => (
                <li key={p.cle} data-type={p.cle}>
                  {p.libelle} : {heures(c[p.cle])}
                </li>
              ))}
            </ul>
          </div>
        )}
      </Donnees>
    </div>
  )
}

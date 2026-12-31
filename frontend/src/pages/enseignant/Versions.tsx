import { useLecture } from '../../api/requetes'
import type { Version } from '../../api/types'
import { Donnees, Vide } from '../../ui/Etats'
import { dateLongue } from '../../ui/format'
import { Statut } from '../../ui/Statut'
import { useEspace } from './Espace'

export function Versions() {
  const { module: m } = useEspace()
  const requete = useLecture<Version[]>(`/api/modules-pedagogiques/${m.id}/versions`)
  return (
    <Donnees requete={requete}>
      {(versions) =>
        versions.length === 0 ? (
          <Vide titre="Aucune version publiée.">
            <p>La première sera créée quand vous publierez ce contenu.</p>
          </Vide>
        ) : (
          <ul className="registre">
            {versions.map((v) => (
              <li key={v.version}>
                <span className="registre-principal">
                  <strong>Version {v.version}</strong>
                  <span className="discret">Publiée le {dateLongue(v.date)}</span>
                </span>
                <Statut valeur={v.statut} libelle={v.statut === 'PUBLIE' ? 'En ligne' : 'Remplacée'} />
              </li>
            ))}
          </ul>
        )
      }
    </Donnees>
  )
}

import { Link } from 'react-router'
import { useLecture, usePage } from '../../api/requetes'
import type { Enseignement, EspacePedagogique } from '../../api/types'
import { useModules } from '../../api/annuaire'
import { Donnees, Vide } from '../../ui/Etats'
import { anneeCourante, compter, depuis } from '../../ui/format'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

const EFFECTIFS = [
  { chemin: '/api/facultes', vers: '/referentiel', singulier: 'faculté' },
  { chemin: '/api/filieres', vers: '/referentiel', singulier: 'filière' },
  { chemin: '/api/modules', vers: '/referentiel', singulier: 'module' },
  { chemin: '/api/professeurs', vers: '/professeurs', singulier: 'professeur' },
]

export function TableauDeBord() {
  const annee = anneeCourante()
  return (
    <Page titre="Tableau de bord" note={`Année universitaire ${annee}`}>
      <h2>À traiter</h2>
      <ATraiter />
      <h2>En service</h2>
      <ul className="effectifs">
        {EFFECTIFS.map((e) => (
          <Effectif key={e.chemin} {...e} filtres={{ statut: 'ACTIF' }} />
        ))}
        <Effectif chemin="/api/enseignements" vers="/affectations" singulier="affectation" filtres={{ statut: 'ACTIVE', annee }} />
      </ul>
    </Page>
  )
}

interface PropsEffectif {
  chemin: string
  vers: string
  singulier: string
  filtres: Record<string, string>
}

function Effectif({ chemin, vers, singulier, filtres }: PropsEffectif) {
  const { data, isError } = usePage<unknown>(chemin, { ...filtres, size: 1 })
  return (
    <li>
      <Link to={vers}>{data ? compter(data.totalElements, singulier) : isError ? `${singulier} : indisponible` : '…'}</Link>
    </li>
  )
}

/** Ce qui attend une décision : affectations fragilisées et contenus à publier. */
function ATraiter() {
  const affectations = usePage<Enseignement>('/api/enseignements', { statut: 'A_REEXAMINER', size: 10 })
  const espaces = useLecture<EspacePedagogique[]>('/api/modules-pedagogiques')
  const { nomModule } = useModules()
  return (
    <Donnees requete={affectations} lignes={3}>
      {(a) => (
        <Donnees requete={espaces} lignes={3}>
          {(e) => {
            const revisions = e.filter((x) => x.statut === 'EN_REVISION')
            if (a.contenu.length + revisions.length === 0) {
              return <Vide titre="Rien n’attend de décision." />
            }
            return (
              <ul className="registre">
                {a.contenu.map((x) => (
                  <li key={x.id}>
                    <span className="registre-principal">
                      <Link to="/affectations?statut=A_REEXAMINER">{nomModule(x.moduleId)}</Link>
                      <span className="discret">{x.motifReexamen}</span>
                    </span>
                    <Statut valeur={x.statut} />
                  </li>
                ))}
                {revisions.map((x) => (
                  <li key={x.id}>
                    <span className="registre-principal">
                      <Link to={`/espaces/${x.id}`}>{x.titre}</Link>
                      <span className="discret">Contenu modifié {depuis(x.modifieLe)}</span>
                    </span>
                    <Statut valeur={x.statut} />
                  </li>
                ))}
              </ul>
            )
          }}
        </Donnees>
      )}
    </Donnees>
  )
}

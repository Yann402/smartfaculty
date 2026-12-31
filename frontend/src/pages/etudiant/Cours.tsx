import { Link } from 'react-router'
import { useLecture } from '../../api/requetes'
import type { EspacePedagogique } from '../../api/types'
import { Donnees, Vide } from '../../ui/Etats'
import { FiltreTexte, useFiltres } from '../../ui/Filtres'
import { Page } from '../../ui/Page'

export function Cours() {
  const filtres = useFiltres()
  const requete = useLecture<EspacePedagogique[]>('/api/modules-pedagogiques')
  const q = filtres.lire('q').toLowerCase()
  return (
    <Page titre="Cours publiés">
      <Donnees requete={requete}>
        {(tous) => {
          const publies = tous.filter((e) => e.versionPubliee > 0 && e.statut !== 'ARCHIVE')
          const visibles = publies.filter((e) => e.titre.toLowerCase().includes(q))
          if (publies.length === 0) {
            return (
              <Vide titre="Aucun cours publié pour l’instant.">
                <p>Ils apparaîtront ici dès que vos enseignants les publieront.</p>
              </Vide>
            )
          }
          return (
            <>
              <div className="filtres">
                <FiltreTexte filtres={filtres} nom="q" libelle="Rechercher un cours" />
              </div>
              {visibles.length === 0 && <Vide titre="Aucun cours ne correspond à cette recherche." />}
              <ul className="registre registre-aere">
                {visibles.map((e) => (
                  <li key={e.id}>
                    <span className="registre-principal">
                      <Link to={`/cours/${e.id}`} className="grand">
                        {e.titre}
                      </Link>
                      {e.niveau && <span className="discret">{e.niveau}</span>}
                      {e.description && <span className="deux-lignes">{e.description}</span>}
                    </span>
                  </li>
                ))}
              </ul>
            </>
          )
        }}
      </Donnees>
    </Page>
  )
}

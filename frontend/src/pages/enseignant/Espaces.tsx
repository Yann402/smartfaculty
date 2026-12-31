import { Plus } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useModules } from '../../api/annuaire'
import { useLecture } from '../../api/requetes'
import type { EspacePedagogique } from '../../api/types'
import { Bouton } from '../../ui/Bouton'
import { Donnees, Vide } from '../../ui/Etats'
import { FiltreListe, FiltreTexte, useFiltres } from '../../ui/Filtres'
import { depuis } from '../../ui/format'
import { FormulaireDialogue } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

const STATUTS = [
  { value: 'BROUILLON', label: 'Brouillons' },
  { value: 'EN_REVISION', label: 'En révision' },
  { value: 'PUBLIE', label: 'Publiés' },
  { value: 'ARCHIVE', label: 'Archivés' },
]

export function Espaces() {
  const naviguer = useNavigate()
  const filtres = useFiltres()
  const [creation, setCreation] = useState(false)
  const requete = useLecture<EspacePedagogique[]>('/api/modules-pedagogiques')
  const { options } = useModules()
  const q = filtres.lire('q').toLowerCase()
  const statut = filtres.lire('statut')
  return (
    <Page
      titre="Contenus"
      actions={
        <Bouton variante="encre" icone={<Plus aria-hidden />} onClick={() => setCreation(true)}>
          Préparer un cours
        </Bouton>
      }
    >
      <div className="filtres">
        <FiltreTexte filtres={filtres} nom="q" libelle="Rechercher" />
        <FiltreListe filtres={filtres} nom="statut" libelle="Statut" options={STATUTS} />
      </div>
      <Donnees requete={requete}>
        {(espaces) => {
          const visibles = espaces.filter((e) => (!statut || e.statut === statut) && e.titre.toLowerCase().includes(q))
          if (visibles.length === 0) return <Vide titre={espaces.length ? 'Aucun cours ne correspond à ces filtres.' : 'Aucun cours en préparation.'} />
          return (
            <ul className="registre">
              {visibles.map((e) => (
                <li key={e.id}>
                  <span className="registre-principal">
                    <Link to={`/espaces/${e.id}`}>{e.titre}</Link>
                    <span className="discret">
                      Modifié {depuis(e.modifieLe)}
                      {e.versionPubliee > 0 && `, version ${e.versionPubliee} en ligne`}
                    </span>
                  </span>
                  <Statut valeur={e.statut} />
                </li>
              ))}
            </ul>
          )
        }}
      </Donnees>
      <FormulaireDialogue
        titre="Préparer un cours"
        ouvert={creation}
        fermer={() => setCreation(false)}
        champs={[{ nom: 'moduleId', libelle: 'Module du référentiel', type: 'recherche', requis: true, options: options.filter((o) => !requete.data?.some((e) => e.moduleId === o.value)) }]}
        action="Préparer"
        versEcriture={(v) => ({ methode: 'POST', chemin: '/api/modules-pedagogiques', corps: v })}
        ensuite={(e) => void naviguer(`/espaces/${(e as EspacePedagogique).id}`)}
      />
    </Page>
  )
}

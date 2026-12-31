import { useEffect, useId, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { Page } from '../api/types'
import { Bouton } from './Bouton'
import type { Option } from './Recherche'

/** Filtres et page gardés dans l'adresse : un lien partagé ou un retour arrière retrouve le même écran. */
export function useFiltres() {
  const [parametres, setParametres] = useSearchParams()
  const changer = (nom: string, valeur: string) =>
    setParametres(
      (p) => {
        const n = new URLSearchParams(p)
        if (valeur) n.set(nom, valeur)
        else n.delete(nom)
        if (nom !== 'page') n.delete('page')
        return n
      },
      { replace: true },
    )
  return { lire: (nom: string) => parametres.get(nom) ?? '', changer }
}

type Filtres = ReturnType<typeof useFiltres>

export function FiltreTexte({ filtres, nom, libelle }: { filtres: Filtres; nom: string; libelle: string }) {
  const id = useId()
  const [texte, setTexte] = useState(filtres.lire(nom))
  const { changer } = filtres
  useEffect(() => {
    if (texte === filtres.lire(nom)) return
    const attente = setTimeout(() => changer(nom, texte.trim()), 300)
    return () => clearTimeout(attente)
    // La recherche ne part qu'après une pause dans la frappe
    // oxlint-disable-next-line react-hooks/exhaustive-deps
  }, [texte])
  return (
    <div className="filtre">
      <label htmlFor={id}>{libelle}</label>
      <input id={id} type="search" value={texte} onChange={(e) => setTexte(e.target.value)} />
    </div>
  )
}

export function FiltreListe({ filtres, nom, libelle, options, tous = 'Tous' }: { filtres: Filtres; nom: string; libelle: string; options: Option[]; tous?: string }) {
  const id = useId()
  return (
    <div className="filtre">
      <label htmlFor={id}>{libelle}</label>
      <select id={id} value={filtres.lire(nom)} onChange={(e) => filtres.changer(nom, e.target.value)}>
        <option value="">{tous}</option>
        {options.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
    </div>
  )
}

export function Pagination({ page, filtres }: { page: Page<unknown>; filtres: Filtres }) {
  if (page.totalPages <= 1) return null
  return (
    <nav className="pagination" aria-label="Pages">
      <Bouton disabled={page.page === 0} onClick={() => filtres.changer('page', String(page.page - 1))}>
        Précédent
      </Bouton>
      <span>
        Page {page.page + 1} sur {page.totalPages}
      </span>
      <Bouton disabled={page.page + 1 >= page.totalPages} onClick={() => filtres.changer('page', String(page.page + 1))}>
        Suivant
      </Bouton>
    </nav>
  )
}

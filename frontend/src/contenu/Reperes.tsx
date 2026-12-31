import { ExternalLink } from 'lucide-react'
import type { ReactNode } from 'react'
import type { Prerequis, Reperes as Donnees } from '../api/types'

const versWeb = (url: string) => /^https?:\/\//i.test(url)

export function LienRessource({ url, titre }: { url: string; titre: string }) {
  return versWeb(url) ? (
    <a href={url} target="_blank" rel="noopener noreferrer">
      {titre} <ExternalLink aria-hidden className="icone-texte" />
      <span className="hors-ecran">(nouvel onglet)</span>
    </a>
  ) : (
    <span>
      {titre} <span className="discret">({url})</span>
    </span>
  )
}

const nature = (p: Prerequis) => (p.obligatoire ? 'indispensable' : 'conseillé')

interface Props {
  reperes: Donnees
  /** Bouton de suppression, fourni seulement par l'éditeur. */
  retirer?: (chemin: string, libelle: string) => ReactNode
}

/** Objectifs, prérequis et ressources d'un module ou d'un chapitre. */
export function Reperes({ reperes: r, retirer }: Props) {
  if (r.objectifs.length + r.prerequis.length + r.ressources.length === 0) return null
  return (
    <dl className="reperes">
      {r.objectifs.length > 0 && (
        <div>
          <dt>Objectifs</dt>
          {r.objectifs.map((o) => (
            <dd key={o.id}>
              <span>
                {o.libelle}
                {o.description && <span className="discret"> {o.description}</span>}
              </span>
              {retirer?.(`/api/objectifs/${o.id}`, o.libelle)}
            </dd>
          ))}
        </div>
      )}
      {r.prerequis.length > 0 && (
        <div>
          <dt>Prérequis</dt>
          {r.prerequis.map((p) => (
            <dd key={p.id}>
              <span>
                {p.description} <span className="discret">({nature(p)})</span>
              </span>
              {retirer?.(`/api/prerequis/${p.id}`, p.description)}
            </dd>
          ))}
        </div>
      )}
      {r.ressources.length > 0 && (
        <div>
          <dt>Ressources</dt>
          {r.ressources.map((x) => (
            <dd key={x.id}>
              <LienRessource url={x.url} titre={x.titre} />
              {retirer?.(`/api/ressources/${x.id}`, x.titre)}
            </dd>
          ))}
        </div>
      )}
    </dl>
  )
}

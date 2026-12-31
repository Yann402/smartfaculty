import type { UseQueryResult } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { ErreurApi } from '../api/client'
import { Bouton } from './Bouton'

export function Chargement({ lignes = 5 }: { lignes?: number }) {
  return (
    <div className="squelette" role="status">
      <span className="hors-ecran">Chargement en cours</span>
      {Array.from({ length: lignes }, (_, i) => (
        <span key={i} style={{ width: `${88 - ((i * 23) % 45)}%` }} />
      ))}
    </div>
  )
}

export function Erreur({ erreur, reessayer }: { erreur: Error; reessayer?: () => void }) {
  // Utile au support pour une panne, inutile quand l'utilisateur peut corriger lui-même
  const reference = erreur instanceof ErreurApi && erreur.statut >= 500 ? erreur.correlationId : undefined
  return (
    <div className="encart encart-erreur" role="alert">
      <p>{erreur.message}</p>
      {reference && <p className="discret">Référence à communiquer : {reference}</p>}
      {reessayer && <Bouton onClick={reessayer}>Réessayer</Bouton>}
    </div>
  )
}

export function Vide({ titre, children }: { titre: string; children?: ReactNode }) {
  return (
    <div className="vide">
      <p className="vide-titre">{titre}</p>
      {children}
    </div>
  )
}

/** Affiche le chargement, l'erreur ou les données : aucune page n'oublie un de ces trois états. */
export function Donnees<T>({ requete, lignes, children }: { requete: UseQueryResult<T>; lignes?: number; children: (d: T) => ReactNode }) {
  if (requete.data !== undefined) {
    return (
      <>
        {requete.isError && <Erreur erreur={requete.error} reessayer={() => void requete.refetch()} />}
        {children(requete.data)}
      </>
    )
  }
  if (requete.isError) return <Erreur erreur={requete.error} reessayer={() => void requete.refetch()} />
  return <Chargement lignes={lignes} />
}

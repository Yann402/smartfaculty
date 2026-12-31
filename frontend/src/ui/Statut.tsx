import { Archive, CircleCheck, CircleX, PenLine, Pencil, TriangleAlert } from 'lucide-react'
import type { ReactNode } from 'react'

type Ton = 'crayon' | 'rouge' | 'vert' | 'gris'

/** Un statut se lit toujours par une icône et un mot, jamais par la seule couleur. */
const STATUTS: Record<string, { libelle: string; ton: Ton; icone: ReactNode }> = {
  BROUILLON: { libelle: 'Brouillon', ton: 'crayon', icone: <Pencil /> },
  EN_REVISION: { libelle: 'En révision', ton: 'rouge', icone: <PenLine /> },
  PUBLIE: { libelle: 'Publié', ton: 'vert', icone: <CircleCheck /> },
  ARCHIVE: { libelle: 'Archivé', ton: 'gris', icone: <Archive /> },
  ACTIF: { libelle: 'Actif', ton: 'vert', icone: <CircleCheck /> },
  INACTIF: { libelle: 'Inactif', ton: 'gris', icone: <CircleX /> },
  ACTIVE: { libelle: 'Active', ton: 'vert', icone: <CircleCheck /> },
  ANNULEE: { libelle: 'Annulée', ton: 'gris', icone: <CircleX /> },
  A_REEXAMINER: { libelle: 'À réexaminer', ton: 'rouge', icone: <TriangleAlert /> },
  EN_ATTENTE: { libelle: 'En cours', ton: 'crayon', icone: <Pencil /> },
  TERMINEE: { libelle: 'À lire', ton: 'rouge', icone: <PenLine /> },
  APPLIQUEE: { libelle: 'Insérée', ton: 'vert', icone: <CircleCheck /> },
  ECHOUEE: { libelle: 'Échec', ton: 'gris', icone: <CircleX /> },
}

export function Statut({ valeur, libelle }: { valeur: string; libelle?: string }) {
  const s = STATUTS[valeur] ?? { libelle: valeur, ton: 'gris', icone: null }
  return (
    <span className={`statut statut-${s.ton}`}>
      {s.icone}
      {libelle ?? s.libelle}
    </span>
  )
}

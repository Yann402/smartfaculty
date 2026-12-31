import type { Module, Professeur } from './types'
import { usePage } from './requetes'

const TAILLE = 100 // maximum accepté par les services

/** Modules du périmètre, pour afficher des noms à la place des identifiants et remplir les listes. */
export function useModules(actif = true) {
  const { data } = usePage<Module>(actif ? '/api/modules' : null, { size: TAILLE, sort: 'intitule' })
  const modules = data?.contenu ?? []
  return {
    modules,
    nomModule: (id: string) => modules.find((m) => m.id === id)?.intitule ?? 'Module hors de cette liste',
    options: modules.filter((m) => m.statut === 'ACTIF').map((m) => ({ value: m.id, label: `${m.intitule} (${m.code})` })),
  }
}

export const nomComplet = (p: Pick<Professeur, 'nom' | 'prenom'>) => `${p.prenom} ${p.nom}`

export function useProfesseurs(actif = true) {
  const { data } = usePage<Professeur>(actif ? '/api/professeurs' : null, { size: TAILLE, sort: 'nom' })
  const professeurs = data?.contenu ?? []
  const nomProfesseur = (id: string) => {
    const p = professeurs.find((x) => x.id === id)
    return p ? nomComplet(p) : 'Professeur hors de cette liste'
  }
  return {
    professeurs,
    nomProfesseur,
    options: professeurs.map((p) => ({ value: p.id, label: `${nomComplet(p)} (${p.matricule})` })),
    optionsActifs: professeurs.filter((p) => p.statut === 'ACTIF').map((p) => ({ value: p.id, label: `${nomComplet(p)} (${p.matricule})` })),
  }
}

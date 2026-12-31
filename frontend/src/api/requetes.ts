import { QueryClient, keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ErreurApi, appeler, type Methode } from './client'
import type { Page } from './types'

/** Une erreur 4xx ne changera pas en insistant ; une panne passagère, peut-être. */
const reessayable = (essais: number, e: Error) => essais < 3 && !(e instanceof ErreurApi && e.statut >= 400 && e.statut < 500)

export const creerClient = () =>
  new QueryClient({ defaultOptions: { queries: { staleTime: 15_000, retry: reessayable, refetchOnWindowFocus: false } } })

interface Options<T> {
  /** Intervalle de relecture en ms, ou faux pour arrêter. */
  suivre?: (donnees: T | undefined) => number | false
}

/** Lecture. Avec un chemin nul, rien n'est demandé. */
export function useLecture<T>(chemin: string | null, options: Options<T> = {}) {
  return useQuery<T>({
    queryKey: [chemin],
    queryFn: ({ signal }) => appeler<T>('GET', chemin!, undefined, signal),
    enabled: chemin !== null,
    placeholderData: keepPreviousData,
    refetchInterval: options.suivre ? (q) => options.suivre!(q.state.data) : false,
  })
}

/** Construit une adresse en ignorant les filtres vides. */
export function adresse(chemin: string, filtres: Record<string, string | number | null | undefined>) {
  const p = new URLSearchParams()
  for (const [nom, valeur] of Object.entries(filtres)) {
    if (valeur !== undefined && valeur !== null && valeur !== '') p.set(nom, String(valeur))
  }
  const suite = p.toString()
  return suite ? `${chemin}?${suite}` : chemin
}

export const usePage = <T>(chemin: string | null, filtres: Record<string, string | number | null | undefined> = {}) =>
  useLecture<Page<T>>(chemin && adresse(chemin, filtres))

export interface Ecriture {
  methode: Exclude<Methode, 'GET'>
  chemin: string
  corps?: unknown
  /** Message affiché une fois l'action réussie. */
  succes?: string
}

interface OptionsEcriture {
  /** Vrai si l'appelant affiche lui-même l'erreur, par exemple dans un formulaire. */
  erreurAffichee?: boolean
}

/** Écriture, puis relecture de ce qui est à l'écran. */
export function useEcriture<T = unknown>({ erreurAffichee = false }: OptionsEcriture = {}) {
  const client = useQueryClient()
  return useMutation<T, Error, Ecriture>({
    mutationFn: ({ methode, chemin, corps }) => appeler<T>(methode, chemin, corps),
    onSuccess: (_, { succes }) => {
      if (succes) toast.success(succes)
      // Sans attendre la relecture : sinon le composant pourrait disparaître avant d'exécuter la suite prévue
      void client.invalidateQueries()
    },
    onError: (e) => {
      if (!erreurAffichee) toast.error(e.message)
    },
  })
}

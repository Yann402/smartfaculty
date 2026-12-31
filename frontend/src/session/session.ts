import { InMemoryWebStorage, UserManager, WebStorageStateStore, type User } from 'oidc-client-ts'
import { useSyncExternalStore } from 'react'
import { EMETTEUR_OIDC } from '../config'

export type Role = 'ADMIN_GLOBAL' | 'ADMIN_FACULTE' | 'COORDINATEUR' | 'ENSEIGNANT' | 'ETUDIANT'

export interface Session {
  identifiant: string
  roles: Role[]
  facultes: string[]
  filieres: string[]
  professeurId: string | null
}

const origine = window.location.origin

/** Authorization Code + PKCE. Les jetons restent en mémoire : ils ne sont jamais écrits dans le navigateur. */
const oidc = new UserManager({
  authority: EMETTEUR_OIDC,
  client_id: 'smartfaculty-web',
  scope: 'openid',
  redirect_uri: `${origine}/connexion/retour`,
  silent_redirect_uri: `${origine}/connexion/silencieuse`,
  post_logout_redirect_uri: `${origine}/`,
  userStore: new WebStorageStateStore({ store: new InMemoryWebStorage() }),
  stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
  automaticSilentRenew: true,
  silentRequestTimeoutInSeconds: 8,
})

let jeton: string | null = null
let session: Session | null = null
const abonnes = new Set<() => void>()

/** Les droits affichés viennent du jeton. Les services les contrôlent de toute façon à chaque appel. */
export function lireJeton(accessToken: string): Session {
  const charge = accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  const c = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(charge), (x) => x.charCodeAt(0))))
  return {
    identifiant: c.sub,
    roles: c.roles ?? [],
    facultes: c.facultes ?? [],
    filieres: c.filieres ?? [],
    professeurId: c.professeur_id ?? null,
  }
}

function retenir(user: User | null) {
  jeton = user?.access_token ?? null
  session = jeton ? lireJeton(jeton) : null
  abonnes.forEach((prevenir) => prevenir())
}

oidc.events.addUserLoaded(retenir)
oidc.events.addAccessTokenExpired(() => retenir(null))

/** À appeler avant l'affichage. Renvoie faux dans la fenêtre cachée du renouvellement, qui n'affiche rien. */
export async function demarrerSession(): Promise<boolean> {
  const { pathname } = window.location
  if (pathname === '/connexion/silencieuse') {
    await oidc.signinSilentCallback()
    return false
  }
  if (pathname === '/connexion/retour') {
    const user = await oidc.signinRedirectCallback().catch(() => null)
    window.history.replaceState(null, '', typeof user?.state === 'string' ? user.state : '/')
    if (user) return true
  }
  await renouveler()
  return true
}

let enCours: Promise<string | null> | null = null

/** Demande un nouveau jeton grâce à la session de security-service. Les appels simultanés partagent la même demande. */
export function renouveler(): Promise<string | null> {
  enCours ??= oidc
    .signinSilent()
    .then((user) => user?.access_token ?? null)
    .catch(() => {
      retenir(null)
      return null
    })
    .finally(() => {
      enCours = null
    })
  return enCours
}

export const jetonCourant = () => jeton

export const seConnecter = () =>
  oidc.signinRedirect({ state: window.location.pathname + window.location.search })

export const seDeconnecter = () => oidc.signoutRedirect()

export function useSession(): Session | null {
  return useSyncExternalStore(
    (prevenir) => {
      abonnes.add(prevenir)
      return () => abonnes.delete(prevenir)
    },
    () => session,
  )
}

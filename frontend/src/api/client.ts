import { PASSERELLE } from '../config'
import { jetonCourant, renouveler } from '../session/session'

/** Erreur au format Problem Details, identique pour les services Java et .NET. */
export class ErreurApi extends Error {
  readonly statut: number
  readonly code: string
  readonly correlationId?: string
  readonly champs: Record<string, string>

  constructor(statut: number, code: string, message: string, correlationId?: string, champs: Record<string, string> = {}) {
    super(message)
    this.statut = statut
    this.code = code
    this.correlationId = correlationId
    this.champs = champs
  }
}

export type Methode = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

/** Tous les échanges passent par la passerelle : aucune autre adresse de service n'est connue ici. */
export async function appeler<T>(methode: Methode, chemin: string, corps?: unknown, signal?: AbortSignal): Promise<T> {
  let reponse = await envoyer(methode, chemin, corps, jetonCourant(), signal)
  if (reponse.status === 401) {
    const nouveau = await renouveler()
    if (nouveau) reponse = await envoyer(methode, chemin, corps, nouveau, signal)
  }
  const texte = await reponse.text()
  const contenu = lireJson(texte)
  if (!reponse.ok) throw traduire(reponse, contenu)
  return contenu as T
}

async function envoyer(methode: Methode, chemin: string, corps: unknown, jeton: string | null, signal?: AbortSignal) {
  try {
    return await fetch(PASSERELLE + chemin, {
      method: methode,
      signal,
      headers: {
        ...(jeton && { Authorization: `Bearer ${jeton}` }),
        ...(corps !== undefined && { 'Content-Type': 'application/json' }),
      },
      body: corps === undefined ? undefined : JSON.stringify(corps),
    })
  } catch (e) {
    if (signal?.aborted) throw e
    throw new ErreurApi(0, 'PASSERELLE_INJOIGNABLE', 'Le serveur ne répond pas. Vérifiez votre connexion, puis réessayez.')
  }
}

function lireJson(texte: string): unknown {
  try {
    return texte ? JSON.parse(texte) : undefined
  } catch {
    return undefined
  }
}

function traduire(reponse: Response, contenu: unknown): ErreurApi {
  const p = (contenu ?? {}) as { detail?: string; code?: string; correlationId?: string; champs?: Record<string, string> }
  const parDefaut =
    reponse.status === 429
      ? 'Trop de demandes en peu de temps. Patientez une minute, puis réessayez.'
      : `La demande a échoué (erreur ${reponse.status}).`
  return new ErreurApi(
    reponse.status,
    p.code ?? `HTTP_${reponse.status}`,
    p.detail ?? parDefaut,
    p.correlationId ?? reponse.headers.get('X-Correlation-Id') ?? undefined,
    p.champs,
  )
}

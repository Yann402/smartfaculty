import { afterEach, describe, expect, it, vi } from 'vitest'

const jetons = vi.hoisted(() => ({ courant: 'ancien' as string | null, renouvelle: 'nouveau' as string | null }))
vi.mock('../session/session', () => ({ jetonCourant: () => jetons.courant, renouveler: async () => jetons.renouvelle }))

import { appeler } from './client'

const reponse = (statut: number, corps: unknown) => new Response(JSON.stringify(corps), { status: statut })

afterEach(() => vi.unstubAllGlobals())

describe('appeler', () => {
  it('renouvelle le jeton une fois après un 401, puis rejoue la demande', async () => {
    const envoi = vi.fn().mockResolvedValueOnce(reponse(401, {})).mockResolvedValueOnce(reponse(200, { ok: true }))
    vi.stubGlobal('fetch', envoi)
    await expect(appeler('GET', '/api/x')).resolves.toEqual({ ok: true })
    expect(envoi.mock.calls.map(([, o]) => o.headers.Authorization)).toEqual(['Bearer ancien', 'Bearer nouveau'])
  })

  it('traduit les Problem Details', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(reponse(409, { code: 'DOUBLON', detail: 'Existe déjà.', correlationId: 'c1', champs: { code: 'pris' } })))
    await expect(appeler('POST', '/api/x', {})).rejects.toMatchObject({ statut: 409, code: 'DOUBLON', message: 'Existe déjà.', correlationId: 'c1', champs: { code: 'pris' } })
  })

  it('explique une passerelle injoignable', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
    await expect(appeler('GET', '/api/x')).rejects.toMatchObject({ code: 'PASSERELLE_INJOIGNABLE' })
  })
})

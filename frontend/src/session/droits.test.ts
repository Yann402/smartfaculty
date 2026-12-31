import { describe, expect, it } from 'vitest'
import { administreFaculte, enseigne, gereFiliere } from './droits'
import { lireJeton, type Session } from './session'

const session = (s: Partial<Session>): Session => ({ identifiant: 'x', roles: [], facultes: [], filieres: [], professeurId: null, ...s })

describe('droits', () => {
  it('limite un administrateur de faculté à ses facultés', () => {
    const s = session({ roles: ['ADMIN_FACULTE'], facultes: ['fst'] })
    expect(administreFaculte(s, 'fst')).toBe(true)
    expect(administreFaculte(s, 'feg')).toBe(false)
  })

  it('limite un coordinateur à ses filières, même dans sa faculté', () => {
    const s = session({ roles: ['COORDINATEUR'], facultes: ['fst'], filieres: ['mia'] })
    expect(gereFiliere(s, 'fst', 'mia')).toBe(true)
    expect(gereFiliere(s, 'fst', 'autre')).toBe(false)
  })

  it('demande une fiche professeur pour enseigner', () => {
    expect(enseigne(session({ roles: ['ENSEIGNANT'] }))).toBe(false)
  })

  it('lit le jeton, accents compris', () => {
    const charge = Buffer.from(JSON.stringify({ sub: 'élise', roles: ['ETUDIANT'] })).toString('base64url')
    expect(lireJeton(`x.${charge}.y`)).toMatchObject({ identifiant: 'élise', roles: ['ETUDIANT'], filieres: [] })
  })
})

import { describe, expect, it } from 'vitest'
import { anneeCourante, compter, dateLongue, depuis } from './format'

describe('format', () => {
  it('accorde en français : zéro est au singulier', () => {
    expect([0, 1, 2].map((n) => compter(n, 'chapitre'))).toEqual(['0 chapitre', '1 chapitre', '2 chapitres'])
  })

  it('change d’année universitaire au 1er septembre', () => {
    expect(anneeCourante(new Date(2026, 7, 31))).toBe('2025-2026')
    expect(anneeCourante(new Date(2026, 8, 1))).toBe('2026-2027')
  })

  it('écrit « 1er » et ne décale pas les dates seules', () => {
    expect(dateLongue('2024-09-01')).toBe('1er septembre 2024')
  })

  it('passe à la date complète après une semaine', () => {
    const maintenant = Date.parse('2026-12-31T12:00:00Z')
    expect(depuis('2026-12-31T11:55:00Z', maintenant)).toBe('il y a 5 minutes')
    expect(depuis('2026-12-01T12:00:00Z', maintenant)).toBe('1er décembre 2026')
  })
})

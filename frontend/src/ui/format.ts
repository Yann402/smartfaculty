const pluriel = new Intl.PluralRules('fr')
const nombre = new Intl.NumberFormat('fr')
const jour = new Intl.DateTimeFormat('fr', { dateStyle: 'long' })
const relatif = new Intl.RelativeTimeFormat('fr', { numeric: 'auto' })

/** « 1 chapitre », « 3 chapitres », « 0 chapitre ». */
export const compter = (n: number, singulier: string, plurielTexte = `${singulier}s`) =>
  `${nombre.format(n)} ${pluriel.select(n) === 'one' ? singulier : plurielTexte}`

export const heures = (n: number) => `${nombre.format(n)} h`

/** Les dates seules (AAAA-MM-JJ) sont lues à midi : aucun décalage de fuseau ne peut changer le jour. */
export const dateLongue = (d: string | Date) =>
  jour.format(typeof d === 'string' && d.length === 10 ? new Date(`${d}T12:00`) : new Date(d)).replace(/^1 /, '1er ')

/** Relatif pendant une semaine, puis date complète. */
export function depuis(d: string, maintenant = Date.now()) {
  const minutes = Math.round((new Date(d).getTime() - maintenant) / 60_000)
  if (Math.abs(minutes) < 60) return relatif.format(minutes, 'minute')
  if (Math.abs(minutes) < 60 * 24) return relatif.format(Math.round(minutes / 60), 'hour')
  if (Math.abs(minutes) < 60 * 24 * 7) return relatif.format(Math.round(minutes / 1440), 'day')
  return dateLongue(d)
}

/** L'année universitaire commence en septembre. */
export function anneeCourante(d = new Date()) {
  const debut = d.getMonth() >= 8 ? d.getFullYear() : d.getFullYear() - 1
  return `${debut}-${debut + 1}`
}

export function anneesProposees(d = new Date()) {
  const debut = Number(anneeCourante(d).slice(0, 4))
  return [debut + 1, debut, debut - 1, debut - 2].map((a) => ({ value: `${a}-${a + 1}`, label: `${a}-${a + 1}` }))
}

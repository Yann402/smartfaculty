import type { Role, Session } from './session'

/** Reprend les règles des services, uniquement pour ne pas proposer une action qui serait refusée. */
const a = (s: Session, ...roles: Role[]) => roles.some((r) => s.roles.includes(r))

export const estAdminGlobal = (s: Session) => a(s, 'ADMIN_GLOBAL')

/** Gère un référentiel : administrateur ou coordinateur, chacun dans son périmètre. */
export const encadre = (s: Session) => a(s, 'ADMIN_GLOBAL', 'ADMIN_FACULTE', 'COORDINATEUR')

export const gereComptes = (s: Session) => a(s, 'ADMIN_GLOBAL', 'ADMIN_FACULTE')

export const enseigne = (s: Session) => a(s, 'ENSEIGNANT') && s.professeurId !== null

export const redige = (s: Session) => encadre(s) || enseigne(s)

export const administreFaculte = (s: Session, faculteId?: string) =>
  estAdminGlobal(s) || (a(s, 'ADMIN_FACULTE') && !!faculteId && s.facultes.includes(faculteId))

export const gereFiliere = (s: Session, faculteId?: string, filiereId?: string) =>
  administreFaculte(s, faculteId) || (a(s, 'COORDINATEUR') && !!filiereId && s.filieres.includes(filiereId))

export const LIBELLES_ROLES: Record<Role, string> = {
  ADMIN_GLOBAL: 'Administrateur global',
  ADMIN_FACULTE: 'Administrateur de faculté',
  COORDINATEUR: 'Coordinateur de filière',
  ENSEIGNANT: 'Enseignant',
  ETUDIANT: 'Étudiant',
}

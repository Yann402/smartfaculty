/** Formes échangées avec la passerelle. Référence : contracts/openapi. */
import type { Role } from '../session/session'

export interface Page<T> {
  contenu: T[]
  page: number
  taille: number
  totalElements: number
  totalPages: number
}

// ---------- Référentiel (filiere-service) ----------

export type StatutReferentiel = 'ACTIF' | 'ARCHIVE'

export interface ElementReferentiel {
  id: string
  code?: string
  nom?: string
  intitule?: string
  statut: StatutReferentiel
}

export interface Faculte extends ElementReferentiel {
  code: string
  nom: string
  ville: string
}

export interface Departement extends ElementReferentiel {
  code: string
  nom: string
  faculteId: string
}

export interface Filiere extends ElementReferentiel {
  code: string
  intitule: string
  niveau: string
  departementId: string
  faculteId: string
}

export interface Semestre extends ElementReferentiel {
  numero: number
  intitule: string
  filiereId: string
  faculteId: string
}

export interface Module extends ElementReferentiel {
  code: string
  intitule: string
  credits: number
  volumeCours: number
  volumeTD: number
  volumeTP: number
  semestreId: string
  filiereId: string
  faculteId: string
}

export interface Noeud {
  id: string
  type: string
  code: string | null
  libelle: string
  statut: StatutReferentiel
  enfants: Noeud[]
}

// ---------- Corps enseignant (professeur-service) ----------

export interface Grade {
  id: string
  code: string
  libelle: string
}

export interface Specialite {
  id: string
  libelle: string
}

export interface Affiliation {
  id: string
  faculteId: string
  departementId: string | null
  dateDebut: string
  dateFin: string | null
}

export interface Professeur {
  id: string
  matricule: string
  nom: string
  prenom: string
  emailProfessionnel: string
  grade: Grade
  userId: string | null
  statut: 'ACTIF' | 'INACTIF'
  specialites: Specialite[]
  affiliations: Affiliation[]
}

// ---------- Affectations (enseignement-service) ----------

export type TypeEnseignement = 'COURS' | 'TD' | 'TP'
export type StatutEnseignement = 'ACTIVE' | 'ANNULEE' | 'A_REEXAMINER'

export interface Enseignement {
  id: string
  moduleId: string
  professeurId: string
  semestreId: string
  filiereId: string
  faculteId: string
  anneeUniversitaire: string
  type: TypeEnseignement
  groupe: string | null
  volumeHoraire: number
  statut: StatutEnseignement
  motifReexamen: string | null
}

export interface Charge {
  cours: number
  td: number
  tp: number
  total: number
}

export interface Projection {
  topic: string
  elements: number
  retard: number
  enEchec: number
  derniereMiseAJour: string | null
}

// ---------- Comptes (security-service) ----------

export interface Compte {
  id: string
  nomUtilisateur: string
  nomAffiche: string
  email: string
  professeurId: string | null
  actif: boolean
  roles: Role[]
  facultes: string[]
  filieres: string[]
}

// ---------- Contenus (module-pedagogique-service) ----------

export type StatutContenu = 'BROUILLON' | 'EN_REVISION' | 'PUBLIE' | 'ARCHIVE'
export type TypeActivite = 'COURS' | 'TD' | 'TP' | 'QUIZ' | 'EXERCICES' | 'ETUDE_DE_CAS' | 'PROJET'
export type TypeGeneration =
  | 'CHAPTER_PLAN' | 'COURSE' | 'SUMMARY' | 'EXAMPLES' | 'TD' | 'TP' | 'EXERCISES'
  | 'CASE_STUDY' | 'PROJECT' | 'QUIZ' | 'OBJECTIVES' | 'PREREQUISITES'

export interface EspacePedagogique {
  id: string
  moduleId: string
  titre: string
  description: string | null
  niveau: string | null
  statut: StatutContenu
  versionPubliee: number
  filiereId: string
  faculteId: string
  modifieLe: string
}

export interface Relisible {
  id: string
  titre: string
  ordre: number
  genereParIa: boolean
  aReviser: boolean
}

export interface Section extends Relisible {
  contenu: string
}

export interface Activite extends Relisible {
  type: TypeActivite
  consigne: string | null
  contenu: string
  corrige: string | null
  dureeMinutes: number | null
}

export interface Objectif {
  id: string
  libelle: string
  description: string | null
}

export interface Prerequis {
  id: string
  cible: 'CHAPITRE' | 'MODULE' | 'CONCEPT'
  cibleId: string | null
  obligatoire: boolean
  description: string
}

export interface Ressource {
  id: string
  type: string
  titre: string
  url: string
  activiteId: string | null
}

export interface Reperes {
  objectifs: Objectif[]
  prerequis: Prerequis[]
  ressources: Ressource[]
}

export interface Chapitre extends Relisible, Reperes {
  description: string | null
  sections: Section[]
  activites: Activite[]
}

export interface DetailEspace extends Reperes {
  module: EspacePedagogique
  elementsAReviser: number
  chapitres: Chapitre[]
}

export interface Version {
  version: number
  statut: StatutContenu
  auteurId: string
  date: string
}

export interface VersionPubliee {
  version: number
  date: string
  contenu: DetailEspace
}

// ---------- Intelligence artificielle ----------

export interface ModeleIa {
  id: string
  nom: string
  fournisseur: string
  modele: string
  actif: boolean
  disponible: boolean
}

export interface DemandeIa {
  id: string
  type: TypeGeneration
  chapitreId: string | null
  modelId: string
  statut: 'EN_ATTENTE' | 'TERMINEE' | 'ECHOUEE' | 'APPLIQUEE'
  proposition: Proposition | null
  erreurCode: string | null
  erreurMessage: string | null
  creeLe: string
  termineLe: string | null
}

/** Union de ce que produisent les schémas JSON d'ai-service ; seuls les champs du type demandé sont remplis. */
export interface Proposition {
  titre?: string
  description?: string
  chapitres?: { titre: string; description: string; objectifs?: string[]; prerequis?: string[]; sections?: string[] }[]
  sections?: { titre: string; contenu: string }[]
  consigne?: string
  dureeMinutes?: number
  contenu?: string
  corrige?: string
  questions?: { enonce: string; choix: string[]; bonneReponse: number; explication: string }[]
  elements?: { libelle: string; description: string }[]
}

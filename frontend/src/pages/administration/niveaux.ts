import type { ElementReferentiel, Filiere, Module, Semestre } from '../../api/types'
import type { Champ, Valeurs } from '../../ui/Formulaire'

export interface Niveau {
  ressource: string
  singulier: string
  pluriel: string
  ajouter: string
  /** Paramètre qui relie l'élément à son parent, dans les filtres comme dans la création. */
  parent?: string
  champs: Champ[]
  resume?: (e: never) => string
}

const code: Champ = { nom: 'code', libelle: 'Code', requis: true, max: 30 }
const nom: Champ = { nom: 'nom', libelle: 'Nom', requis: true, max: 150 }
const intitule: Champ = { nom: 'intitule', libelle: 'Intitulé', requis: true, max: 150 }
const volume = (n: string, libelle: string): Champ => ({ nom: n, libelle, type: 'nombre', requis: true, min: 0 })

/** Les cinq niveaux du référentiel suivent tous le même écran : seule cette description change. */
export const NIVEAUX: Niveau[] = [
  {
    ressource: 'facultes',
    singulier: 'faculté',
    pluriel: 'Facultés',
    ajouter: 'Ajouter une faculté',
    champs: [code, nom, { nom: 'ville', libelle: 'Ville', requis: true, max: 100 }],
    resume: (f: { ville: string }) => f.ville,
  },
  {
    ressource: 'departements',
    singulier: 'département',
    pluriel: 'Départements',
    ajouter: 'Ajouter un département',
    parent: 'faculteId',
    champs: [code, nom],
  },
  {
    ressource: 'filieres',
    singulier: 'filière',
    pluriel: 'Filières',
    ajouter: 'Ajouter une filière',
    parent: 'departementId',
    champs: [code, intitule, { nom: 'niveau', libelle: 'Niveau', requis: true, max: 30, aide: 'Par exemple Master' }],
    resume: (f: Filiere) => f.niveau,
  },
  {
    ressource: 'semestres',
    singulier: 'semestre',
    pluriel: 'Semestres',
    ajouter: 'Ajouter un semestre',
    parent: 'filiereId',
    champs: [{ nom: 'numero', libelle: 'Numéro', type: 'nombre', requis: true, min: 1, max: 12 }, intitule],
    resume: (s: Semestre) => `Semestre ${s.numero}`,
  },
  {
    ressource: 'modules',
    singulier: 'module',
    pluriel: 'Modules',
    ajouter: 'Ajouter un module',
    parent: 'semestreId',
    champs: [
      code,
      intitule,
      { nom: 'credits', libelle: 'Crédits', type: 'nombre', requis: true, min: 1 },
      volume('volumeCours', 'Heures de cours'),
      volume('volumeTD', 'Heures de TD'),
      volume('volumeTP', 'Heures de TP'),
    ],
    resume: (m: Module) => `${m.credits} crédits, ${m.volumeCours} h de cours, ${m.volumeTD} h de TD, ${m.volumeTP} h de TP`,
  },
]

export const nommer = (e: ElementReferentiel) => e.nom ?? e.intitule ?? ''

/** Les nombres saisis arrivent en texte : on les convertit d'après la description des champs. */
export const versCorps = (champs: Champ[], v: Valeurs) =>
  Object.fromEntries(champs.map((c) => [c.nom, c.type === 'nombre' ? Number(v[c.nom]) : (v[c.nom] as string).trim()]))

export const versValeurs = (champs: Champ[], e: object): Valeurs =>
  Object.fromEntries(champs.map((c) => [c.nom, String((e as Record<string, unknown>)[c.nom] ?? '')]))

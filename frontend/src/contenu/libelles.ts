import type { TypeActivite, TypeGeneration } from '../api/types'

export const ACTIVITES: Record<TypeActivite, string> = {
  COURS: 'Cours',
  TD: 'TD',
  TP: 'TP',
  QUIZ: 'Quiz',
  EXERCICES: 'Exercices',
  ETUDE_DE_CAS: 'Étude de cas',
  PROJET: 'Projet',
}

export const GENERATIONS: Record<TypeGeneration, { libelle: string; surLeModule?: boolean }> = {
  CHAPTER_PLAN: { libelle: 'Plan du cours', surLeModule: true },
  OBJECTIVES: { libelle: 'Objectifs et compétences', surLeModule: true },
  PREREQUISITES: { libelle: 'Prérequis', surLeModule: true },
  COURSE: { libelle: 'Cours rédigé' },
  SUMMARY: { libelle: 'Résumé' },
  EXAMPLES: { libelle: 'Exemples' },
  TD: { libelle: 'TD avec corrigé' },
  TP: { libelle: 'TP avec corrigé' },
  EXERCISES: { libelle: 'Exercices corrigés' },
  QUIZ: { libelle: 'Quiz' },
  CASE_STUDY: { libelle: 'Étude de cas' },
  PROJECT: { libelle: 'Projet' },
}

export const enOptions = <T extends string>(r: Record<T, string>) =>
  Object.entries(r).map(([value, label]) => ({ value, label: label as string }))

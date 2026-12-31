import { ArrowDown, ArrowUp, Check, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useModules } from '../../api/annuaire'
import { useEcriture } from '../../api/requetes'
import type { Activite, Chapitre, DetailEspace, Relisible, Section } from '../../api/types'
import { ACTIVITES, enOptions } from '../../contenu/libelles'
import { Rendu } from '../../contenu/Rendu'
import { Reperes } from '../../contenu/Reperes'
import { Bouton, BoutonIcone, BoutonLien } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Vide } from '../../ui/Etats'
import { FormulaireDialogue, type Champ, type Valeurs } from '../../ui/Formulaire'
import { useEspace } from './Espace'

interface Fenetre {
  titre: string
  champs: Champ[]
  initiales?: Valeurs
  methode: 'POST' | 'PUT'
  chemin: string
  succes: string
  versCorps?: (v: Valeurs) => unknown
  large?: boolean
}

const titre: Champ = { nom: 'titre', libelle: 'Titre', requis: true, max: 200 }
const CHAMPS_CHAPITRE: Champ[] = [titre, { nom: 'description', libelle: 'Description', type: 'long', max: 2000 }]
const CHAMPS_SECTION: Champ[] = [
  titre,
  { nom: 'contenu', libelle: 'Texte', type: 'markdown', max: 20000, aide: 'Markdown. Équations entre $…$, code et schémas Mermaid entre ```.' },
]
const CHAMPS_ACTIVITE: Champ[] = [
  { nom: 'type', libelle: 'Type', type: 'liste', requis: true, options: enOptions(ACTIVITES) },
  titre,
  { nom: 'dureeMinutes', libelle: 'Durée en minutes', type: 'nombre', min: 1, max: 6000 },
  { nom: 'consigne', libelle: 'Consigne', type: 'long', max: 5000 },
  { nom: 'contenu', libelle: 'Énoncé', type: 'markdown', max: 20000 },
  { nom: 'corrige', libelle: 'Corrigé', type: 'markdown', max: 20000, aide: 'Visible des enseignants seulement.' },
]

const versActivite = (v: Valeurs) => ({ ...v, dureeMinutes: v.dureeMinutes ? Number(v.dureeMinutes) : null })
const deActivite = (a: Activite): Valeurs => ({
  type: a.type, titre: a.titre, consigne: a.consigne ?? '', contenu: a.contenu, corrige: a.corrige ?? '', dureeMinutes: a.dureeMinutes ? String(a.dureeMinutes) : '',
})

export function Editeur() {
  const detail = useEspace()
  const [parametres] = useSearchParams()
  const [fenetre, setFenetre] = useState<Fenetre | null>(null)
  const chapitre = detail.chapitres.find((c) => c.id === parametres.get('chapitre'))
  const modifiable = detail.module.statut !== 'ARCHIVE'

  return (
    <div className="editeur">
      <Sommaire
        detail={detail}
        courant={chapitre?.id}
        ajouter={
          modifiable
            ? () =>
                setFenetre({ titre: 'Ajouter un chapitre', champs: CHAMPS_CHAPITRE, methode: 'POST', chemin: `/api/modules-pedagogiques/${detail.module.id}/chapitres`, succes: 'Chapitre ajouté' })
            : undefined
        }
      />
      <fieldset className="feuille" disabled={!modifiable}>
        <legend className="hors-ecran">Contenu</legend>
        {chapitre ? <VueChapitre key={chapitre.id} chapitre={chapitre} detail={detail} ouvrir={setFenetre} /> : <Presentation detail={detail} ouvrir={setFenetre} />}
      </fieldset>
      {fenetre && (
        <FormulaireDialogue
          titre={fenetre.titre}
          ouvert
          large={fenetre.large}
          fermer={() => setFenetre(null)}
          champs={fenetre.champs}
          initiales={fenetre.initiales}
          action={fenetre.methode === 'POST' ? 'Ajouter' : 'Enregistrer'}
          versEcriture={(v) => ({ methode: fenetre.methode, chemin: fenetre.chemin, corps: fenetre.versCorps?.(v) ?? v, succes: fenetre.succes })}
        />
      )}
    </div>
  )
}

function Sommaire({ detail, courant, ajouter }: { detail: DetailEspace; courant?: string; ajouter?: () => void }) {
  return (
    <nav className="sommaire" aria-label="Sommaire du cours">
      <Link to="." aria-current={courant ? undefined : 'page'}>
        Présentation
      </Link>
      <ol>
        {detail.chapitres.map((c, i) => {
          const aRelire = c.aReviser || [...c.sections, ...c.activites].some((x) => x.aReviser)
          return (
            <li key={c.id}>
              <Link to={`?chapitre=${c.id}`} aria-current={courant === c.id ? 'page' : undefined}>
                <span className="sommaire-numero">{i + 1}</span>
                <span className="sommaire-titre">
                  <span>{c.titre}</span>
                </span>
                {aRelire && <span className="point-relecture" role="img" aria-label="à relire" />}
              </Link>
              {ajouter && courant === c.id && (
                <span className="sommaire-ordre">
                  <Deplacer elements={detail.chapitres} rang={i} chemin={`/api/modules-pedagogiques/${detail.module.id}/chapitres/ordre`} />
                </span>
              )}
            </li>
          )
        })}
      </ol>
      {ajouter && (
        <Bouton variante="texte" icone={<Plus aria-hidden />} onClick={ajouter}>
          Ajouter un chapitre
        </Bouton>
      )}
    </nav>
  )
}

/** Monter ou descendre d'un rang : utilisable au clavier et au doigt, contrairement au glisser-déposer. */
function Deplacer({ elements, rang, chemin }: { elements: Relisible[]; rang: number; chemin: string }) {
  const envoi = useEcriture()
  const deplacer = (vers: number) => {
    const ids = elements.map((e) => e.id)
    ids.splice(vers, 0, ...ids.splice(rang, 1))
    envoi.mutate({ methode: 'PUT', chemin, corps: { ids } })
  }
  const nom = elements[rang].titre
  return (
    <>
      <BoutonIcone libelle={`Monter ${nom}`} disabled={rang === 0 || envoi.isPending} onClick={() => deplacer(rang - 1)}>
        <ArrowUp />
      </BoutonIcone>
      <BoutonIcone libelle={`Descendre ${nom}`} disabled={rang === elements.length - 1 || envoi.isPending} onClick={() => deplacer(rang + 1)}>
        <ArrowDown />
      </BoutonIcone>
    </>
  )
}

function Retirer({ chemin, libelle, quoi }: { chemin: string; libelle: string; quoi: string }) {
  return (
    <Confirmation
      declencheur={
        <BoutonIcone libelle={`Supprimer ${libelle}`}>
          <Trash2 />
        </BoutonIcone>
      }
      titre={`Supprimer « ${libelle} » ?`}
      consequence={`${quoi} sera retiré du brouillon, définitivement. La version déjà publiée ne change pas.`}
      action="Supprimer"
      ecriture={{ methode: 'DELETE', chemin, succes: 'Suppression effectuée' }}
    />
  )
}

/** L'annotation en marge, au crayon tant que personne n'a relu le texte de l'IA. */
function Annotation({ element: e, chemin, vide = false }: { element: Relisible; chemin: string; vide?: boolean }) {
  const envoi = useEcriture()
  if (!e.genereParIa || vide) return null
  if (!e.aReviser) return <p className="annotation annotation-relue">Écrit par l’IA, relu</p>
  return (
    <div className="annotation">
      <p>Écrit par l’IA, à relire</p>
      <Bouton
        icone={<Check aria-hidden />}
        enCours={envoi.isPending}
        onClick={() => envoi.mutate({ methode: 'PATCH', chemin: `${chemin}/revision`, succes: 'Relecture notée' })}
      >
        J’ai relu
      </Bouton>
    </div>
  )
}

type Ouvrir = (f: Fenetre) => void

function Presentation({ detail, ouvrir }: { detail: DetailEspace; ouvrir: Ouvrir }) {
  const { module: m } = detail
  const base = `/api/modules-pedagogiques/${m.id}`
  return (
    <article>
      <div className="bloc">
        <div className="bloc-tete">
          <h2>Présentation</h2>
          <BoutonIcone
            libelle="Modifier la présentation"
            onClick={() =>
              ouvrir({
                titre: 'Modifier la présentation',
                champs: [titre, { nom: 'niveau', libelle: 'Niveau', max: 50, aide: 'Par exemple Master 2. Guide aussi l’IA.' }, { nom: 'description', libelle: 'Description', type: 'long', max: 4000 }],
                initiales: { titre: m.titre, niveau: m.niveau ?? '', description: m.description ?? '' },
                methode: 'PUT', chemin: base, succes: 'Présentation enregistrée',
              })
            }
          >
            <Pencil />
          </BoutonIcone>
        </div>
        {m.niveau && <p className="discret">{m.niveau}</p>}
        {m.description ? <Rendu texte={m.description} /> : <p className="discret">Pas encore de description.</p>}
        <BlocReperes base={base} reperes={detail} ouvrir={ouvrir} />
      </div>
      {detail.chapitres.length === 0 && (
        <Vide titre="Le cours n’a pas encore de chapitre.">
          <p>Ajoutez-en un, ou demandez un plan à l’IA et corrigez-le.</p>
          <BoutonLien to="studio" variante="encre">
            Demander un plan
          </BoutonLien>
        </Vide>
      )}
    </article>
  )
}

function VueChapitre({ chapitre: c, detail, ouvrir }: { chapitre: Chapitre; detail: DetailEspace; ouvrir: Ouvrir }) {
  const base = `/api/chapitres/${c.id}`
  return (
    <article>
      <div className="bloc" data-crayon={c.aReviser || undefined}>
        <Annotation element={c} chemin={base} />
        <div className="bloc-tete">
          <h2>{c.titre}</h2>
          <BoutonIcone
            libelle="Modifier le chapitre"
            onClick={() => ouvrir({ titre: 'Modifier le chapitre', champs: CHAMPS_CHAPITRE, initiales: { titre: c.titre, description: c.description ?? '' }, methode: 'PUT', chemin: base, succes: 'Chapitre enregistré' })}
          >
            <Pencil />
          </BoutonIcone>
          <Retirer chemin={base} libelle={c.titre} quoi="Le chapitre et tout son contenu" />
        </div>
        {c.description && <Rendu texte={c.description} />}
        <BlocReperes base={base} reperes={c} ouvrir={ouvrir} chapitres={detail.chapitres.filter((x) => x.id !== c.id)} activites={c.activites} />
      </div>

      {c.sections.map((s, i) => (
        <BlocSection key={s.id} section={s} rang={i} chapitre={c} ouvrir={ouvrir} />
      ))}
      <Bouton icone={<Plus aria-hidden />} onClick={() => ouvrir({ titre: 'Ajouter une section', champs: CHAMPS_SECTION, methode: 'POST', chemin: `${base}/sections`, succes: 'Section ajoutée', large: true })}>
        Ajouter une section
      </Bouton>

      <h2 className="intertitre">Activités</h2>
      {c.activites.map((a, i) => (
        <BlocActivite key={a.id} activite={a} rang={i} chapitre={c} ouvrir={ouvrir} />
      ))}
      <Bouton
        icone={<Plus aria-hidden />}
        onClick={() => ouvrir({ titre: 'Ajouter une activité', champs: CHAMPS_ACTIVITE, methode: 'POST', chemin: `${base}/activites`, succes: 'Activité ajoutée', versCorps: versActivite, large: true })}
      >
        Ajouter une activité
      </Bouton>
    </article>
  )
}

function BlocSection({ section: s, rang, chapitre, ouvrir }: { section: Section; rang: number; chapitre: Chapitre; ouvrir: Ouvrir }) {
  const chemin = `/api/sections/${s.id}`
  return (
    <section className="bloc" data-crayon={s.aReviser || undefined}>
      <Annotation element={s} chemin={chemin} vide={!s.contenu} />
      <div className="bloc-tete">
        <h3>{s.titre}</h3>
        <Deplacer elements={chapitre.sections} rang={rang} chemin={`/api/chapitres/${chapitre.id}/sections/ordre`} />
        <BoutonIcone
          libelle={`Modifier ${s.titre}`}
          onClick={() => ouvrir({ titre: 'Modifier la section', champs: CHAMPS_SECTION, initiales: { titre: s.titre, contenu: s.contenu }, methode: 'PUT', chemin, succes: 'Section enregistrée', large: true })}
        >
          <Pencil />
        </BoutonIcone>
        <Retirer chemin={chemin} libelle={s.titre} quoi="La section" />
      </div>
      {s.contenu ? <Rendu texte={s.contenu} /> : <p className="discret">Section vide : écrivez-la, ou demandez un cours à l’IA pour la remplir.</p>}
    </section>
  )
}

function BlocActivite({ activite: a, rang, chapitre, ouvrir }: { activite: Activite; rang: number; chapitre: Chapitre; ouvrir: Ouvrir }) {
  const chemin = `/api/activites/${a.id}`
  return (
    <section className="bloc" data-crayon={a.aReviser || undefined}>
      <Annotation element={a} chemin={chemin} />
      <div className="bloc-tete">
        <h3>{a.titre}</h3>
        <Deplacer elements={chapitre.activites} rang={rang} chemin={`/api/chapitres/${chapitre.id}/activites/ordre`} />
        <BoutonIcone
          libelle={`Modifier ${a.titre}`}
          onClick={() => ouvrir({ titre: 'Modifier l’activité', champs: CHAMPS_ACTIVITE, initiales: deActivite(a), methode: 'PUT', chemin, succes: 'Activité enregistrée', versCorps: versActivite, large: true })}
        >
          <Pencil />
        </BoutonIcone>
        <Retirer chemin={chemin} libelle={a.titre} quoi="L’activité" />
      </div>
      <p className="discret">
        {ACTIVITES[a.type]}
        {a.dureeMinutes && `, ${a.dureeMinutes} min`}
      </p>
      {a.consigne && <Rendu texte={a.consigne} />}
      <Rendu texte={a.contenu} />
      {a.corrige && (
        <details className="corrige">
          <summary>Corrigé, jamais montré aux étudiants</summary>
          <Rendu texte={a.corrige} />
        </details>
      )}
    </section>
  )
}

interface PropsReperes {
  base: string
  reperes: Pick<DetailEspace, 'objectifs' | 'prerequis' | 'ressources'>
  ouvrir: Ouvrir
  /** Présent pour un chapitre : ses prérequis visent d'autres chapitres, ceux du module visent d'autres modules. */
  chapitres?: Chapitre[]
  activites?: Activite[]
}

function BlocReperes({ base, reperes, ouvrir, chapitres, activites = [] }: PropsReperes) {
  const { options: modules } = useModules(!chapitres)
  const cible = chapitres ? 'CHAPITRE' : 'MODULE'
  const cibles = chapitres ? chapitres.map((c) => ({ value: c.id, label: c.titre })) : modules
  const ajouterObjectif = () =>
    ouvrir({
      titre: 'Ajouter un objectif',
      champs: [{ nom: 'libelle', libelle: 'Objectif ou compétence', requis: true, max: 300 }, { nom: 'description', libelle: 'Précision', type: 'long', max: 1000 }],
      methode: 'POST', chemin: `${base}/objectifs`, succes: 'Objectif ajouté',
    })
  const ajouterPrerequis = () =>
    ouvrir({
      titre: 'Ajouter un prérequis',
      champs: [
        { nom: 'cible', libelle: 'Nature', type: 'liste', requis: true, options: [{ value: 'CONCEPT', label: 'Une notion' }, { value: cible, label: chapitres ? 'Un autre chapitre' : 'Un autre module' }] },
        { nom: 'cibleId', libelle: chapitres ? 'Chapitre' : 'Module', type: 'recherche', requis: true, options: cibles, si: (v) => v.cible === cible },
        { nom: 'description', libelle: 'Ce qu’il faut savoir', requis: true, max: 1000 },
        { nom: 'obligatoire', libelle: 'Importance', type: 'liste', requis: true, options: [{ value: 'oui', label: 'Indispensable' }, { value: 'non', label: 'Conseillé' }] },
      ],
      initiales: { cible: 'CONCEPT', obligatoire: 'oui' },
      methode: 'POST', chemin: `${base}/prerequis`, succes: 'Prérequis ajouté',
      versCorps: (v) => ({ cible: v.cible, cibleId: v.cible === cible ? v.cibleId : null, description: v.description, obligatoire: v.obligatoire === 'oui' }),
    })
  const ajouterRessource = () =>
    ouvrir({
      titre: 'Ajouter une ressource',
      champs: [
        { nom: 'titre', libelle: 'Titre', requis: true, max: 200 },
        { nom: 'type', libelle: 'Type', type: 'liste', requis: true, options: ['Article', 'Livre', 'Vidéo', 'Jeu de données', 'Code', 'Autre'].map((t) => ({ value: t, label: t })) },
        { nom: 'url', libelle: 'Adresse', requis: true, max: 1000, motif: { valeur: /^https?:\/\/\S+$/, message: 'Adresse complète, qui commence par https://' } },
        ...(activites.length ? [{ nom: 'activiteId', libelle: 'Activité liée', type: 'liste' as const, options: activites.map((a) => ({ value: a.id, label: a.titre })) }] : []),
      ],
      methode: 'POST', chemin: `${base}/ressources`, succes: 'Ressource ajoutée',
      versCorps: (v) => ({ ...v, activiteId: v.activiteId || null }),
    })
  return (
    <>
      <Reperes reperes={reperes} retirer={(chemin, libelle) => <Retirer chemin={chemin} libelle={libelle} quoi="Cet élément" />} />
      <div className="actions actions-texte">
        <Bouton variante="texte" icone={<Plus aria-hidden />} onClick={ajouterObjectif}>
          Objectif
        </Bouton>
        <Bouton variante="texte" icone={<Plus aria-hidden />} onClick={ajouterPrerequis}>
          Prérequis
        </Bouton>
        <Bouton variante="texte" icone={<Plus aria-hidden />} onClick={ajouterRessource}>
          Ressource
        </Bouton>
      </div>
    </>
  )
}

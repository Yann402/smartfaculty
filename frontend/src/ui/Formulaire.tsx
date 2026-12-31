import { useId, type ReactNode } from 'react'
import { Controller, useForm, type RegisterOptions } from 'react-hook-form'
import { ErreurApi } from '../api/client'
import { useEcriture, type Ecriture } from '../api/requetes'
import { Rendu } from '../contenu/Rendu'
import { Bouton } from './Bouton'
import { Dialogue } from './Dialogue'
import { Erreur } from './Etats'
import { Recherche, type Option } from './Recherche'

export type Valeurs = Record<string, string | string[]>

export interface Champ {
  nom: string
  libelle: string
  type?: 'texte' | 'nombre' | 'email' | 'motdepasse' | 'date' | 'long' | 'markdown' | 'liste' | 'recherche' | 'cases'
  requis?: boolean
  min?: number
  /** Longueur maximale d'un texte, ou valeur maximale d'un nombre. */
  max?: number
  motif?: { valeur: RegExp; message: string }
  aide?: string
  options?: Option[]
  /** N'affiche le champ que si la condition est remplie. */
  si?: (v: Valeurs) => boolean
}

function regles(c: Champ): RegisterOptions<Valeurs, string> {
  const nombre = c.type === 'nombre'
  return {
    required: c.requis ? `${c.libelle} : à renseigner` : false,
    pattern: c.motif && { value: c.motif.valeur, message: c.motif.message },
    ...(nombre
      ? {
          min: c.min === undefined ? undefined : { value: c.min, message: `Minimum ${c.min}` },
          max: c.max === undefined ? undefined : { value: c.max, message: `Maximum ${c.max}` },
        }
      : {
          minLength: c.min === undefined ? undefined : { value: c.min, message: `${c.min} caractères minimum` },
          maxLength: c.max === undefined ? undefined : { value: c.max, message: `${c.max} caractères maximum` },
        }),
    validate: (v) => !c.requis || typeof v !== 'string' || v.trim() !== '' || `${c.libelle} : à renseigner`,
  }
}

const TYPES_HTML = { nombre: 'number', email: 'email', motdepasse: 'password', date: 'date' } as const

interface Props {
  champs: Champ[]
  initiales?: Valeurs
  action: string
  /** Traduit la saisie en appel à la passerelle. */
  versEcriture: (v: Valeurs) => Ecriture
  ensuite?: (reponse: unknown) => void
  annuler?: () => void
}

export function Formulaire({ champs, initiales = {}, action, versEcriture, ensuite, annuler }: Props) {
  const base = useId()
  const envoi = useEcriture({ erreurAffichee: true })
  const { register, control, handleSubmit, setError, watch, formState } = useForm<Valeurs>({
    defaultValues: Object.fromEntries(champs.map((c) => [c.nom, initiales[c.nom] ?? (c.type === 'cases' ? [] : '')])),
  })
  const valeurs = watch()
  const visibles = champs.filter((c) => !c.si || c.si(valeurs))

  const envoyer = handleSubmit((v) =>
    envoi.mutate(versEcriture(v), {
      onSuccess: ensuite,
      onError: (e) => {
        if (e instanceof ErreurApi) {
          for (const [nom, message] of Object.entries(e.champs)) setError(nom, { message })
        }
      },
    }),
  )

  function saisie(c: Champ, id: string, invalide: boolean): ReactNode {
    const commun = { id, 'aria-invalid': invalide, 'aria-describedby': `${id}-aide`, ...register(c.nom, regles(c)) }
    switch (c.type) {
      case 'long':
        return <textarea rows={4} {...commun} />
      case 'markdown':
        return (
          <div className="cote-a-cote">
            <textarea rows={14} {...commun} />
            <div className="apercu" aria-label="Aperçu" tabIndex={0} role="region">
              {valeurs[c.nom] ? <Rendu texte={valeurs[c.nom] as string} /> : <p className="discret">L'aperçu s'affiche ici.</p>}
            </div>
          </div>
        )
      case 'liste':
        return (
          <select {...commun}>
            <option value="">{c.requis ? 'Choisir' : 'Aucun'}</option>
            {c.options?.map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </select>
        )
      case 'recherche':
        return (
          <Controller
            name={c.nom}
            control={control}
            rules={regles(c)}
            render={({ field }) => (
              <Recherche id={id} options={c.options ?? []} valeur={field.value as string} changer={field.onChange} invalide={invalide} />
            )}
          />
        )
      default:
        return (
          <input
            type={TYPES_HTML[c.type as keyof typeof TYPES_HTML] ?? 'text'}
            autoComplete={c.type === 'motdepasse' ? 'new-password' : 'off'}
            {...commun}
          />
        )
    }
  }

  return (
    <form className="formulaire" onSubmit={(e) => void envoyer(e)} noValidate>
      {visibles.map((c) => {
        const id = `${base}-${c.nom}`
        const erreur = formState.errors[c.nom]?.message as string | undefined
        const aide = (
          <p id={`${id}-aide`} className={erreur ? 'champ-erreur' : 'champ-aide'} role={erreur ? 'alert' : undefined}>
            {erreur ?? c.aide}
          </p>
        )
        if (c.type === 'cases') {
          return (
            <fieldset key={c.nom} className="champ">
              <legend>{c.libelle}</legend>
              <div className="cases">
                {c.options?.map((o) => (
                  <label key={o.value}>
                    <input type="checkbox" value={o.value} {...register(c.nom, regles(c))} />
                    {o.label}
                  </label>
                ))}
              </div>
              {aide}
            </fieldset>
          )
        }
        return (
          <div key={c.nom} className="champ">
            <label htmlFor={id}>
              {c.libelle}
              {!c.requis && <span className="discret"> (facultatif)</span>}
            </label>
            {saisie(c, id, !!erreur)}
            {aide}
          </div>
        )
      })}
      {envoi.isError && <Erreur erreur={envoi.error} />}
      <div className="actions actions-fin">
        {annuler && <Bouton onClick={annuler}>Annuler</Bouton>}
        <Bouton variante="encre" type="submit" enCours={envoi.isPending}>
          {action}
        </Bouton>
      </div>
    </form>
  )
}

/** Le même formulaire, dans une fenêtre qui se ferme une fois l'action réussie. */
export function FormulaireDialogue({ titre, ouvert, fermer, large, ensuite, ...reste }: Omit<Props, 'annuler'> & { titre: string; ouvert: boolean; fermer: () => void; large?: boolean }) {
  return (
    <Dialogue titre={titre} ouvert={ouvert} fermer={fermer} large={large}>
      <Formulaire
        {...reste}
        annuler={fermer}
        ensuite={(r) => {
          fermer()
          ensuite?.(r)
        }}
      />
    </Dialogue>
  )
}

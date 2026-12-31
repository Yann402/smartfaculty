import { LoaderCircle } from 'lucide-react'
import type { ComponentProps, ReactNode } from 'react'
import { Link, type LinkProps } from 'react-router'

type Variante = 'encre' | 'ligne' | 'texte' | 'rouge'

interface Apparence {
  variante?: Variante
  icone?: ReactNode
}

export function Bouton({
  variante = 'ligne',
  icone,
  enCours = false,
  disabled,
  children,
  type = 'button',
  ...reste
}: ComponentProps<'button'> & Apparence & { enCours?: boolean }) {
  return (
    <button {...reste} type={type} className={`bouton bouton-${variante}`} disabled={disabled || enCours} aria-busy={enCours}>
      {enCours ? <LoaderCircle className="tourne" aria-hidden /> : icone}
      {children}
    </button>
  )
}

export function BoutonLien({ variante = 'ligne', icone, children, ...reste }: LinkProps & Apparence) {
  return (
    <Link {...reste} className={`bouton bouton-${variante}`}>
      {icone}
      {children}
    </Link>
  )
}

/** Action secondaire réduite à une icône : le libellé reste lu par les lecteurs d'écran et au survol. */
export function BoutonIcone({ libelle, children, ...reste }: ComponentProps<'button'> & { libelle: string }) {
  return (
    <button type="button" {...reste} className="bouton-icone" aria-label={libelle} title={libelle}>
      {children}
    </button>
  )
}

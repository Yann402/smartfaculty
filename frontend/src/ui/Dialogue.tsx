import { AlertDialog } from '@base-ui/react/alert-dialog'
import { Dialog } from '@base-ui/react/dialog'
import { X } from 'lucide-react'
import { useState, type ReactElement, type ReactNode } from 'react'
import { useEcriture, type Ecriture } from '../api/requetes'
import { Bouton } from './Bouton'
import { Erreur } from './Etats'

interface Props {
  titre: string
  ouvert: boolean
  fermer: () => void
  large?: boolean
  children: ReactNode
}

export function Dialogue({ titre, ouvert, fermer, large, children }: Props) {
  return (
    <Dialog.Root open={ouvert} onOpenChange={(o) => !o && fermer()}>
      <Dialog.Portal>
        <Dialog.Backdrop className="voile" />
        <Dialog.Popup className={large ? 'dialogue dialogue-large' : 'dialogue'}>
          <div className="dialogue-tete">
            <Dialog.Title>{titre}</Dialog.Title>
            <Dialog.Close className="bouton-icone" aria-label="Fermer">
              <X />
            </Dialog.Close>
          </div>
          {children}
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

interface PropsConfirmation {
  declencheur: ReactElement
  titre: string
  /** Ce qui va se passer, en clair. */
  consequence: string
  action: string
  ecriture: Ecriture
  /** Rouge pour ce qui retire, encre pour ce qui ajoute. */
  variante?: 'rouge' | 'encre'
  ensuite?: () => void
}

/** Toute action difficile à annuler passe par ici. */
export function Confirmation({ declencheur, titre, consequence, action, ecriture, variante = 'rouge', ensuite }: PropsConfirmation) {
  const [ouvert, setOuvert] = useState(false)
  const envoi = useEcriture({ erreurAffichee: true })
  const confirmer = () =>
    envoi.mutate(ecriture, {
      onSuccess: () => {
        setOuvert(false)
        ensuite?.()
      },
    })
  return (
    <AlertDialog.Root
      open={ouvert}
      onOpenChange={(o) => {
        setOuvert(o)
        envoi.reset()
      }}
    >
      <AlertDialog.Trigger render={declencheur} />
      <AlertDialog.Portal>
        <AlertDialog.Backdrop className="voile" />
        <AlertDialog.Popup className="dialogue">
          <AlertDialog.Title>{titre}</AlertDialog.Title>
          <AlertDialog.Description>{consequence}</AlertDialog.Description>
          {envoi.isError && <Erreur erreur={envoi.error} />}
          <div className="actions actions-fin">
            <AlertDialog.Close className="bouton bouton-ligne">Annuler</AlertDialog.Close>
            <Bouton variante={variante} enCours={envoi.isPending} onClick={confirmer}>
              {action}
            </Bouton>
          </div>
        </AlertDialog.Popup>
      </AlertDialog.Portal>
    </AlertDialog.Root>
  )
}

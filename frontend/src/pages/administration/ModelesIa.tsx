import { useState } from 'react'
import { useEcriture, useLecture } from '../../api/requetes'
import type { ModeleIa } from '../../api/types'
import { Bouton } from '../../ui/Bouton'
import { Donnees } from '../../ui/Etats'
import { FormulaireDialogue } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

export function ModelesIa() {
  const requete = useLecture<ModeleIa[]>('/api/ai/models')
  const bascule = useEcriture()
  const [edition, setEdition] = useState<ModeleIa | null>(null)
  return (
    <Page titre="Modèles d’IA">
      <Donnees requete={requete}>
        {(modeles) => (
          <ul className="registre">
            {modeles.map((m) => (
              <li key={m.id}>
                <span className="registre-principal">
                  <strong>{m.nom}</strong>
                  <span className="discret">
                    {m.fournisseur === 'SIMULE' ? 'Réponses fictives, réservées aux tests' : m.modele}
                  </span>
                </span>
                <Statut valeur={m.actif ? 'ACTIF' : 'INACTIF'} />
                <span className="registre-actions">
                  {m.fournisseur !== 'SIMULE' && (
                    <Bouton variante="texte" onClick={() => setEdition(m)}>
                      Changer de version
                    </Bouton>
                  )}
                  <Bouton
                    disabled={bascule.isPending}
                    onClick={() => bascule.mutate({ methode: 'PATCH', chemin: `/api/ai/models/${m.id}`, corps: { actif: !m.actif }, succes: m.actif ? 'Modèle désactivé' : 'Modèle activé' })}
                  >
                    {m.actif ? 'Désactiver' : 'Activer'}
                  </Bouton>
                </span>
              </li>
            ))}
          </ul>
        )}
      </Donnees>
      <FormulaireDialogue
        titre={`Version de ${edition?.nom ?? ''}`}
        ouvert={edition !== null}
        fermer={() => setEdition(null)}
        champs={[{ nom: 'modele', libelle: 'Identifiant du modèle', requis: true, max: 100, aide: 'Tel qu’écrit chez le fournisseur' }]}
        initiales={{ modele: edition?.modele ?? '' }}
        action="Enregistrer"
        versEcriture={(v) => ({ methode: 'PATCH', chemin: `/api/ai/models/${edition?.id}`, corps: { actif: edition?.actif, modele: v.modele }, succes: 'Modèle enregistré' })}
      />
    </Page>
  )
}

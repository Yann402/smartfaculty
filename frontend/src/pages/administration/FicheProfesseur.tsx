import { useState } from 'react'
import { useParams } from 'react-router'
import { nomComplet } from '../../api/annuaire'
import { useLecture } from '../../api/requetes'
import type { Professeur } from '../../api/types'
import { administreFaculte } from '../../session/droits'
import { useSession } from '../../session/session'
import { Bouton } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees } from '../../ui/Etats'
import { dateLongue } from '../../ui/format'
import { FormulaireDialogue } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'
import { ChargeHoraire } from '../ChargeHoraire'
import { champsIdentite, useNomenclatures } from './Professeurs'

const CHEMIN = [{ libelle: 'Professeurs', vers: '/professeurs' }]

export function FicheProfesseur() {
  const { id } = useParams()
  const requete = useLecture<Professeur>(`/api/professeurs/${id}`)
  return requete.data ? (
    <Fiche p={requete.data} />
  ) : (
    <Page titre="Professeur" chemin={CHEMIN}>
      <Donnees requete={requete}>{() => null}</Donnees>
    </Page>
  )
}

function Fiche({ p }: { p: Professeur }) {
  const session = useSession()!
  const n = useNomenclatures()
  const [fenetre, setFenetre] = useState<'identite' | 'affiliation' | null>(null)
  const [cloture, setCloture] = useState<string | null>(null)
  const actif = p.statut === 'ACTIF'
  const modifiable = p.affiliations.some((a) => administreFaculte(session, a.faculteId)) || administreFaculte(session)
  const faculte = (id: string) => n.facultes.find((f) => f.value === id)?.label ?? 'Autre faculté'
  const departement = (id: string | null) => n.departements.find((d) => d.id === id)?.nom

  return (
    <Page
      titre={nomComplet(p)}
      chemin={CHEMIN}
      note={<Statut valeur={p.statut} />}
      actions={
        modifiable && (
          <>
            <Confirmation
              declencheur={<Bouton>{actif ? 'Désactiver' : 'Réactiver'}</Bouton>}
              titre={`${actif ? 'Désactiver' : 'Réactiver'} ${nomComplet(p)} ?`}
              consequence={
                actif
                  ? 'Aucune nouvelle affectation ne sera possible. Les affectations en cours seront signalées à réexaminer.'
                  : 'De nouvelles affectations redeviendront possibles.'
              }
              action={actif ? 'Désactiver' : 'Réactiver'}
              variante={actif ? 'rouge' : 'encre'}
              ecriture={{ methode: 'PATCH', chemin: `/api/professeurs/${p.id}/statut`, corps: { statut: actif ? 'INACTIF' : 'ACTIF' }, succes: actif ? 'Professeur désactivé' : 'Professeur réactivé' }}
            />
            <Bouton variante="encre" onClick={() => setFenetre('identite')}>
              Modifier
            </Bouton>
          </>
        )
      }
    >
      <dl className="fiche">
        <div>
          <dt>Matricule</dt>
          <dd>{p.matricule}</dd>
        </div>
        <div>
          <dt>Grade</dt>
          <dd>{p.grade.libelle}</dd>
        </div>
        <div>
          <dt>Adresse</dt>
          <dd>
            <a href={`mailto:${p.emailProfessionnel}`}>{p.emailProfessionnel}</a>
          </dd>
        </div>
        <div>
          <dt>Spécialités</dt>
          <dd>{p.specialites.map((s) => s.libelle).join(', ') || 'Aucune'}</dd>
        </div>
      </dl>

      <h2>Charge horaire</h2>
      <ChargeHoraire professeurId={p.id} />

      <div className="titre-actions">
        <h2>Affiliations</h2>
        {modifiable && <Bouton onClick={() => setFenetre('affiliation')}>Ajouter une affiliation</Bouton>}
      </div>
      <ul className="registre">
        {p.affiliations.map((a) => (
          <li key={a.id}>
            <span className="registre-principal">
              <strong>{faculte(a.faculteId)}</strong>
              <span className="discret">
                {departement(a.departementId) && `${departement(a.departementId)}, `}depuis le {dateLongue(a.dateDebut)}
                {a.dateFin && `, jusqu’au ${dateLongue(a.dateFin)}`}
              </span>
            </span>
            {!a.dateFin && administreFaculte(session, a.faculteId) && (
              <Bouton variante="texte" onClick={() => setCloture(a.id)}>
                Mettre fin
              </Bouton>
            )}
          </li>
        ))}
      </ul>

      <FormulaireDialogue
        titre="Modifier l’identité"
        ouvert={fenetre === 'identite'}
        fermer={() => setFenetre(null)}
        champs={champsIdentite(n)}
        initiales={{ prenom: p.prenom, nom: p.nom, emailProfessionnel: p.emailProfessionnel, gradeId: p.grade.id, specialiteIds: p.specialites.map((s) => s.id) }}
        action="Enregistrer"
        versEcriture={(v) => ({ methode: 'PUT', chemin: `/api/professeurs/${p.id}`, corps: { ...v, userId: p.userId }, succes: 'Modification enregistrée' })}
      />
      <FormulaireDialogue
        titre="Ajouter une affiliation"
        ouvert={fenetre === 'affiliation'}
        fermer={() => setFenetre(null)}
        champs={[
          { nom: 'faculteId', libelle: 'Faculté', type: 'liste', requis: true, options: n.facultes },
          {
            nom: 'departementId',
            libelle: 'Département',
            type: 'liste',
            options: n.departements.map((d) => ({ value: d.id, label: `${d.nom} (${faculte(d.faculteId)})` })),
          },
          { nom: 'dateDebut', libelle: 'À partir du', type: 'date', requis: true },
        ]}
        action="Ajouter"
        versEcriture={(v) => ({
          methode: 'POST',
          chemin: `/api/professeurs/${p.id}/affiliations`,
          corps: { ...v, departementId: v.departementId || null },
          succes: 'Affiliation ajoutée',
        })}
      />
      <FormulaireDialogue
        titre="Mettre fin à l’affiliation"
        ouvert={cloture !== null}
        fermer={() => setCloture(null)}
        champs={[{ nom: 'dateFin', libelle: 'Dernier jour', type: 'date', requis: true, aide: 'L’affiliation reste visible dans l’historique.' }]}
        action="Mettre fin"
        versEcriture={(v) => ({ methode: 'PATCH', chemin: `/api/professeurs/${p.id}/affiliations/${cloture}/cloture`, corps: v, succes: 'Affiliation terminée' })}
      />
    </Page>
  )
}

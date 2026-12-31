import { KeyRound, Pencil, Plus, UserCheck, UserX } from 'lucide-react'
import { useState } from 'react'
import { useProfesseurs } from '../../api/annuaire'
import { usePage } from '../../api/requetes'
import type { Compte, Faculte, Filiere } from '../../api/types'
import { estAdminGlobal, LIBELLES_ROLES } from '../../session/droits'
import { useSession, type Role } from '../../session/session'
import { Bouton, BoutonIcone } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees, Vide } from '../../ui/Etats'
import { Pagination, useFiltres } from '../../ui/Filtres'
import { FormulaireDialogue, type Champ } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

/** Rôles qu'un administrateur de faculté peut confier. */
const DELEGABLES: Role[] = ['COORDINATEUR', 'ENSEIGNANT', 'ETUDIANT']

const motDePasse: Champ = { nom: 'motDePasse', libelle: 'Mot de passe', type: 'motdepasse', requis: true, min: 10, max: 72, aide: '10 caractères minimum' }

export function Comptes() {
  const session = useSession()!
  const filtres = useFiltres()
  const [edition, setEdition] = useState<Compte | 'nouveau' | null>(null)
  const [reinitialisation, setReinitialisation] = useState<Compte | null>(null)
  const requete = usePage<Compte>('/api/comptes', { page: filtres.lire('page'), sort: 'nomUtilisateur' })
  const { options: professeurs } = useProfesseurs()
  const facultes = usePage<Faculte>('/api/facultes', { size: 100, sort: 'nom' }).data?.contenu ?? []
  const filieres = usePage<Filiere>('/api/filieres', { size: 100, sort: 'intitule' }).data?.contenu ?? []
  const roles = (Object.keys(LIBELLES_ROLES) as Role[]).filter((r) => estAdminGlobal(session) || DELEGABLES.includes(r))

  const champs: Champ[] = [
    ...(edition === 'nouveau'
      ? [
          {
            nom: 'nomUtilisateur',
            libelle: 'Nom d’utilisateur',
            requis: true,
            motif: { valeur: /^[a-z0-9._-]{3,60}$/, message: '3 à 60 caractères : minuscules, chiffres, point, tiret' },
          },
          motDePasse,
        ]
      : []),
    { nom: 'nomAffiche', libelle: 'Nom affiché', requis: true, max: 150 },
    { nom: 'email', libelle: 'Adresse', type: 'email', requis: true, max: 150, motif: { valeur: /^\S+@\S+\.\S+$/, message: 'Adresse incomplète' } },
    { nom: 'roles', libelle: 'Rôles', type: 'cases', requis: true, options: roles.map((r) => ({ value: r, label: LIBELLES_ROLES[r] })) },
    { nom: 'facultes', libelle: 'Facultés accessibles', type: 'cases', options: facultes.map((f) => ({ value: f.id, label: f.nom })) },
    {
      nom: 'filieres',
      libelle: 'Filières accessibles',
      type: 'cases',
      options: filieres.map((f) => ({ value: f.id, label: f.intitule })),
      si: (v) => v.roles.includes('COORDINATEUR') || v.roles.includes('ETUDIANT'),
    },
    {
      nom: 'professeurId',
      libelle: 'Fiche professeur',
      type: 'recherche',
      options: professeurs,
      aide: 'Relie le compte à ses enseignements.',
      si: (v) => v.roles.includes('ENSEIGNANT'),
    },
  ]

  return (
    <Page
      titre="Comptes et rôles"
      actions={
        <Bouton variante="encre" icone={<Plus aria-hidden />} onClick={() => setEdition('nouveau')}>
          Créer un compte
        </Bouton>
      }
    >
      <Donnees requete={requete}>
        {(page) =>
          page.contenu.length === 0 ? (
            <Vide titre="Aucun compte dans votre périmètre." />
          ) : (
            <ul className="registre">
              {page.contenu.map((c) => (
                <li key={c.id}>
                  <span className="registre-principal">
                    <strong>{c.nomAffiche}</strong>
                    <span className="discret">
                      {c.nomUtilisateur}, {c.roles.map((r) => LIBELLES_ROLES[r].toLowerCase()).join(', ')}
                    </span>
                  </span>
                  <Statut valeur={c.actif ? 'ACTIF' : 'INACTIF'} />
                  <span className="registre-actions">
                    <BoutonIcone libelle={`Modifier ${c.nomAffiche}`} onClick={() => setEdition(c)}>
                      <Pencil />
                    </BoutonIcone>
                    <BoutonIcone libelle={`Changer le mot de passe de ${c.nomAffiche}`} onClick={() => setReinitialisation(c)}>
                      <KeyRound />
                    </BoutonIcone>
                    {c.nomUtilisateur !== session.identifiant && (
                      <Confirmation
                        declencheur={<BoutonIcone libelle={`${c.actif ? 'Désactiver' : 'Réactiver'} ${c.nomAffiche}`}>{c.actif ? <UserX /> : <UserCheck />}</BoutonIcone>}
                        titre={`${c.actif ? 'Désactiver' : 'Réactiver'} le compte de ${c.nomAffiche} ?`}
                        consequence={c.actif ? 'Cette personne ne pourra plus se connecter. Rien n’est supprimé.' : 'Cette personne pourra de nouveau se connecter.'}
                        action={c.actif ? 'Désactiver' : 'Réactiver'}
                        variante={c.actif ? 'rouge' : 'encre'}
                        ecriture={{ methode: 'PATCH', chemin: `/api/comptes/${c.id}/statut`, corps: { actif: !c.actif }, succes: c.actif ? 'Compte désactivé' : 'Compte réactivé' }}
                      />
                    )}
                  </span>
                </li>
              ))}
            </ul>
          )
        }
      </Donnees>
      {requete.data && <Pagination page={requete.data} filtres={filtres} />}

      {edition && (
        <FormulaireDialogue
          titre={edition === 'nouveau' ? 'Créer un compte' : `Modifier ${edition.nomAffiche}`}
          ouvert
          fermer={() => setEdition(null)}
          champs={champs}
          initiales={edition === 'nouveau' ? {} : { nomAffiche: edition.nomAffiche, email: edition.email, roles: edition.roles, facultes: edition.facultes, filieres: edition.filieres, professeurId: edition.professeurId ?? '' }}
          action={edition === 'nouveau' ? 'Créer' : 'Enregistrer'}
          versEcriture={(v) => ({
            methode: edition === 'nouveau' ? 'POST' : 'PUT',
            chemin: edition === 'nouveau' ? '/api/comptes' : `/api/comptes/${edition.id}`,
            corps: { ...v, professeurId: v.professeurId || null },
            succes: edition === 'nouveau' ? 'Compte créé' : 'Compte enregistré',
          })}
        />
      )}
      <FormulaireDialogue
        titre={`Nouveau mot de passe pour ${reinitialisation?.nomAffiche ?? ''}`}
        ouvert={reinitialisation !== null}
        fermer={() => setReinitialisation(null)}
        champs={[motDePasse]}
        action="Changer le mot de passe"
        versEcriture={(v) => ({ methode: 'PATCH', chemin: `/api/comptes/${reinitialisation?.id}/mot-de-passe`, corps: v, succes: 'Mot de passe changé' })}
      />
    </Page>
  )
}

import { Ban, Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { useModules, useProfesseurs } from '../../api/annuaire'
import { usePage } from '../../api/requetes'
import type { Enseignement, Faculte, Filiere, Semestre } from '../../api/types'
import { gereFiliere } from '../../session/droits'
import { useSession } from '../../session/session'
import { Bouton, BoutonIcone } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees, Vide } from '../../ui/Etats'
import { FiltreListe, Pagination, useFiltres } from '../../ui/Filtres'
import { anneeCourante, anneesProposees, heures } from '../../ui/format'
import { FormulaireDialogue } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

const TYPES = [
  { value: 'COURS', label: 'Cours' },
  { value: 'TD', label: 'TD' },
  { value: 'TP', label: 'TP' },
]

const STATUTS = [
  { value: 'ACTIVE', label: 'Actives' },
  { value: 'A_REEXAMINER', label: 'À réexaminer' },
  { value: 'ANNULEE', label: 'Annulées' },
]

export function Affectations() {
  const session = useSession()!
  const filtres = useFiltres()
  const [edition, setEdition] = useState<Enseignement | 'nouvelle' | null>(null)
  const { nomModule, options: modules } = useModules()
  const { nomProfesseur, options: professeurs, optionsActifs } = useProfesseurs()
  const facultes = usePage<Faculte>('/api/facultes', { size: 100, sort: 'nom' }).data?.contenu ?? []
  const filieres = usePage<Filiere>('/api/filieres', { size: 100, sort: 'intitule' }).data?.contenu ?? []
  const filiereId = filtres.lire('filiereId')
  const semestres = usePage<Semestre>(filiereId ? '/api/semestres' : null, { filiereId, size: 100, sort: 'numero' }).data?.contenu ?? []
  const requete = usePage<Enseignement>('/api/enseignements', {
    professeurId: filtres.lire('professeurId'),
    faculteId: filtres.lire('faculteId'),
    filiereId,
    semestreId: filtres.lire('semestreId'),
    type: filtres.lire('type'),
    annee: filtres.lire('annee'),
    statut: filtres.lire('statut'),
    page: filtres.lire('page'),
    sort: 'creeLe,desc',
  })

  return (
    <Page
      titre="Affectations"
      actions={
        <Bouton variante="encre" icone={<Plus aria-hidden />} onClick={() => setEdition('nouvelle')}>
          Affecter un professeur
        </Bouton>
      }
    >
      <div className="filtres">
        <FiltreListe filtres={filtres} nom="professeurId" libelle="Professeur" options={professeurs} />
        <FiltreListe filtres={filtres} nom="faculteId" libelle="Faculté" options={facultes.map((f) => ({ value: f.id, label: f.nom }))} tous="Toutes" />
        <FiltreListe filtres={filtres} nom="filiereId" libelle="Filière" options={filieres.map((f) => ({ value: f.id, label: f.intitule }))} tous="Toutes" />
        {semestres.length > 0 && <FiltreListe filtres={filtres} nom="semestreId" libelle="Semestre" options={semestres.map((s) => ({ value: s.id, label: s.intitule }))} />}
        <FiltreListe filtres={filtres} nom="annee" libelle="Année" options={anneesProposees()} tous="Toutes" />
        <FiltreListe filtres={filtres} nom="type" libelle="Type" options={TYPES} />
        <FiltreListe filtres={filtres} nom="statut" libelle="Statut" options={STATUTS} />
      </div>
      <Donnees requete={requete}>
        {(page) =>
          page.contenu.length === 0 ? (
            <Vide titre="Aucune affectation ne correspond à ces filtres." />
          ) : (
            <div className="defile">
              <table>
                <thead>
                  <tr>
                    <th>Module</th>
                    <th>Professeur</th>
                    <th>Type</th>
                    <th>Groupe</th>
                    <th className="nombre">Volume</th>
                    <th>Année</th>
                    <th>Statut</th>
                    <th>
                      <span className="hors-ecran">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {page.contenu.map((e) => (
                    <tr key={e.id}>
                      <td>
                        <strong>{nomModule(e.moduleId)}</strong>
                        {e.motifReexamen && <p className="discret">{e.motifReexamen}</p>}
                      </td>
                      <td>{nomProfesseur(e.professeurId)}</td>
                      <td>{TYPES.find((t) => t.value === e.type)?.label}</td>
                      <td>{e.groupe || 'Tous'}</td>
                      <td className="nombre">{heures(e.volumeHoraire)}</td>
                      <td>{e.anneeUniversitaire}</td>
                      <td>
                        <Statut valeur={e.statut} />
                      </td>
                      <td className="cellule-actions">
                        {e.statut !== 'ANNULEE' && gereFiliere(session, e.faculteId, e.filiereId) && (
                          <>
                            <BoutonIcone libelle="Modifier l’affectation" onClick={() => setEdition(e)}>
                              <Pencil />
                            </BoutonIcone>
                            <Confirmation
                              declencheur={
                                <BoutonIcone libelle="Annuler l’affectation">
                                  <Ban />
                                </BoutonIcone>
                              }
                              titre="Annuler cette affectation ?"
                              consequence={`${nomProfesseur(e.professeurId)} n’enseignera plus « ${nomModule(e.moduleId)} » à ce titre et perdra le droit d’en modifier les contenus. Les heures seront retirées de sa charge.`}
                              action="Annuler l’affectation"
                              ecriture={{ methode: 'PATCH', chemin: `/api/enseignements/${e.id}/annulation`, succes: 'Affectation annulée' }}
                            />
                          </>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        }
      </Donnees>
      {requete.data && <Pagination page={requete.data} filtres={filtres} />}

      {edition && (
        <FormulaireDialogue
          titre={edition === 'nouvelle' ? 'Affecter un professeur' : 'Modifier l’affectation'}
          ouvert
          fermer={() => setEdition(null)}
          champs={[
            { nom: 'moduleId', libelle: 'Module', type: 'recherche', requis: true, options: modules },
            { nom: 'professeurId', libelle: 'Professeur', type: 'recherche', requis: true, options: optionsActifs },
            { nom: 'anneeUniversitaire', libelle: 'Année', type: 'liste', requis: true, options: anneesProposees() },
            { nom: 'type', libelle: 'Type', type: 'liste', requis: true, options: TYPES },
            { nom: 'groupe', libelle: 'Groupe', max: 30, aide: 'Laissez vide si toute la promotion est concernée.' },
            { nom: 'volumeHoraire', libelle: 'Volume en heures', type: 'nombre', requis: true, min: 1 },
          ]}
          initiales={
            edition === 'nouvelle'
              ? { anneeUniversitaire: anneeCourante(), type: 'COURS' }
              : { ...edition, groupe: edition.groupe ?? '', volumeHoraire: String(edition.volumeHoraire), motifReexamen: '' }
          }
          action={edition === 'nouvelle' ? 'Affecter' : 'Enregistrer'}
          versEcriture={(v) => ({
            methode: edition === 'nouvelle' ? 'POST' : 'PUT',
            chemin: edition === 'nouvelle' ? '/api/enseignements' : `/api/enseignements/${edition.id}`,
            corps: { ...v, groupe: v.groupe || null, volumeHoraire: Number(v.volumeHoraire) },
            succes: edition === 'nouvelle' ? 'Professeur affecté' : 'Affectation enregistrée',
          })}
        />
      )}
    </Page>
  )
}

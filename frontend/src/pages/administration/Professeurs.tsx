import { Plus } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { nomComplet } from '../../api/annuaire'
import { useLecture, usePage } from '../../api/requetes'
import type { Departement, Faculte, Grade, Professeur, Specialite } from '../../api/types'
import { gereComptes } from '../../session/droits'
import { useSession } from '../../session/session'
import { Bouton } from '../../ui/Bouton'
import { Donnees, Vide } from '../../ui/Etats'
import { FiltreListe, FiltreTexte, Pagination, useFiltres } from '../../ui/Filtres'
import { FormulaireDialogue, type Champ } from '../../ui/Formulaire'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'
import { nommer } from './niveaux'

export function useNomenclatures() {
  const grades = useLecture<Grade[]>('/api/grades').data ?? []
  const specialites = useLecture<Specialite[]>('/api/specialites').data ?? []
  const facultes = usePage<Faculte>('/api/facultes', { size: 100, sort: 'nom' }).data?.contenu ?? []
  const departements = usePage<Departement>('/api/departements', { size: 100, sort: 'nom' }).data?.contenu ?? []
  return {
    grades: grades.map((g) => ({ value: g.id, label: g.libelle })),
    specialites: specialites.map((s) => ({ value: s.id, label: s.libelle })),
    facultes: facultes.map((f) => ({ value: f.id, label: nommer(f) })),
    departements,
  }
}

export function champsIdentite(n: ReturnType<typeof useNomenclatures>): Champ[] {
  return [
    { nom: 'prenom', libelle: 'Prénom', requis: true, max: 100 },
    { nom: 'nom', libelle: 'Nom', requis: true, max: 100 },
    { nom: 'emailProfessionnel', libelle: 'Adresse professionnelle', type: 'email', requis: true, max: 150, motif: { valeur: /^\S+@\S+\.\S+$/, message: 'Adresse incomplète, par exemple nom@universite.ma' } },
    { nom: 'gradeId', libelle: 'Grade', type: 'liste', requis: true, options: n.grades },
    { nom: 'specialiteIds', libelle: 'Spécialités', type: 'cases', options: n.specialites },
  ]
}

export function Professeurs() {
  const session = useSession()!
  const naviguer = useNavigate()
  const filtres = useFiltres()
  const n = useNomenclatures()
  const [ajout, setAjout] = useState(false)
  const [nomenclature, setNomenclature] = useState(false)
  const faculteId = filtres.lire('faculteId')
  const requete = usePage<Professeur>('/api/professeurs', {
    q: filtres.lire('q'),
    faculteId,
    departementId: filtres.lire('departementId'),
    specialite: filtres.lire('specialite'),
    gradeId: filtres.lire('gradeId'),
    statut: filtres.lire('statut'),
    page: filtres.lire('page'),
    sort: 'nom',
  })
  const departements = n.departements.filter((d) => !faculteId || d.faculteId === faculteId).map((d) => ({ value: d.id, label: d.nom }))

  return (
    <Page
      titre="Professeurs"
      actions={
        gereComptes(session) && (
          <>
            <Bouton onClick={() => setNomenclature(true)}>Ajouter une spécialité</Bouton>
            <Bouton variante="encre" icone={<Plus aria-hidden />} onClick={() => setAjout(true)}>
              Ajouter un professeur
            </Bouton>
          </>
        )
      }
    >
      <div className="filtres">
        <FiltreTexte filtres={filtres} nom="q" libelle="Nom ou matricule" />
        <FiltreListe filtres={filtres} nom="faculteId" libelle="Faculté" options={n.facultes} tous="Toutes" />
        <FiltreListe filtres={filtres} nom="departementId" libelle="Département" options={departements} />
        <FiltreListe filtres={filtres} nom="specialite" libelle="Spécialité" options={n.specialites.map((s) => ({ ...s, value: s.label }))} tous="Toutes" />
        <FiltreListe filtres={filtres} nom="gradeId" libelle="Grade" options={n.grades} />
        <FiltreListe filtres={filtres} nom="statut" libelle="Statut" options={[{ value: 'ACTIF', label: 'Actifs' }, { value: 'INACTIF', label: 'Inactifs' }]} />
      </div>
      <Donnees requete={requete}>
        {(page) =>
          page.contenu.length === 0 ? (
            <Vide titre="Aucun professeur ne correspond à ces filtres." />
          ) : (
            <ul className="registre">
              {page.contenu.map((p) => (
                <li key={p.id}>
                  <span className="registre-code">{p.matricule}</span>
                  <span className="registre-principal">
                    <Link to={`/professeurs/${p.id}`}>{nomComplet(p)}</Link>
                    <span className="discret">{[p.grade.libelle, ...p.specialites.map((s) => s.libelle)].join(', ')}</span>
                  </span>
                  <Statut valeur={p.statut} />
                </li>
              ))}
            </ul>
          )
        }
      </Donnees>
      {requete.data && <Pagination page={requete.data} filtres={filtres} />}

      <FormulaireDialogue
        titre="Ajouter un professeur"
        ouvert={ajout}
        fermer={() => setAjout(false)}
        champs={[
          { nom: 'matricule', libelle: 'Matricule', requis: true, max: 30 },
          ...champsIdentite(n),
          { nom: 'faculteId', libelle: 'Faculté', type: 'liste', requis: true, options: n.facultes },
          { nom: 'dateDebut', libelle: 'Affilié depuis le', type: 'date', requis: true },
        ]}
        action="Ajouter"
        versEcriture={({ faculteId: f, dateDebut, ...v }) => ({
          methode: 'POST',
          chemin: '/api/professeurs',
          corps: { ...v, affiliations: [{ faculteId: f, dateDebut }] },
          succes: 'Professeur ajouté',
        })}
        ensuite={(p) => void naviguer(`/professeurs/${(p as Professeur).id}`)}
      />
      <FormulaireDialogue
        titre="Ajouter une spécialité"
        ouvert={nomenclature}
        fermer={() => setNomenclature(false)}
        champs={[{ nom: 'libelle', libelle: 'Spécialité', requis: true, max: 100 }]}
        action="Ajouter"
        versEcriture={(v) => ({ methode: 'POST', chemin: '/api/specialites', corps: v, succes: 'Spécialité ajoutée' })}
      />
    </Page>
  )
}

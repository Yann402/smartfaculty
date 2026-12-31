import { Archive, ArchiveRestore, Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { useLecture, usePage } from '../../api/requetes'
import type { ElementReferentiel, Noeud } from '../../api/types'
import { administreFaculte, estAdminGlobal, gereFiliere } from '../../session/droits'
import { useSession, type Session } from '../../session/session'
import { Bouton, BoutonIcone } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees, Vide } from '../../ui/Etats'
import { FiltreListe, FiltreTexte, Pagination, useFiltres } from '../../ui/Filtres'
import { FormulaireDialogue } from '../../ui/Formulaire'
import { Page, type Etape } from '../../ui/Page'
import { Statut } from '../../ui/Statut'
import { NIVEAUX, nommer, versCorps, versValeurs, type Niveau } from './niveaux'

type Element = ElementReferentiel & { faculteId?: string; filiereId?: string }

/** Droit d'ajouter ou de modifier à ce niveau, d'après l'élément (ou son parent pour un ajout). */
function peutGerer(s: Session, rang: number, faculteId?: string, filiereId?: string) {
  if (rang === 0) return estAdminGlobal(s)
  return rang < 3 ? administreFaculte(s, faculteId) : gereFiliere(s, faculteId, filiereId)
}

/** Remonte les parents un à un pour écrire le chemin complet. */
function useAncetres(rang: number, id?: string): Element[] {
  const e4 = useLecture<Element>(rang === 3 && id ? `/api/semestres/${id}` : null).data
  const idFiliere = rang === 2 ? id : e4?.filiereId
  const e3 = useLecture<Element & { departementId: string }>(idFiliere ? `/api/filieres/${idFiliere}` : null).data
  const idDepartement = rang === 1 ? id : e3?.departementId
  const e2 = useLecture<Element>(idDepartement ? `/api/departements/${idDepartement}` : null).data
  const idFaculte = rang === 0 ? id : e2?.faculteId
  const e1 = useLecture<Element>(idFaculte ? `/api/facultes/${idFaculte}` : null).data
  return [e1, e2, e3, e4].slice(0, rang + 1).filter((e) => e !== undefined)
}

/** Un écran pour les cinq niveaux : /referentiel, puis /referentiel/facultes/{id}, et ainsi de suite. */
export function Referentiel() {
  const { ressource, id } = useParams()
  const rangParent = NIVEAUX.findIndex((n) => n.ressource === ressource)
  const ancetres = useAncetres(rangParent, id)
  if (ressource && (rangParent < 0 || rangParent > 3)) return <Navigate to="/referentiel" replace />

  const niveau = NIVEAUX[rangParent + 1]
  const parent = ancetres[rangParent]
  const chemin: Etape[] = ressource
    ? [{ libelle: 'Référentiel', vers: '/referentiel' }, ...ancetres.slice(0, -1).map((a, i) => ({ libelle: nommer(a), vers: `/referentiel/${NIVEAUX[i].ressource}/${a.id}` }))]
    : []
  // La clé remet les formulaires et la recherche à zéro quand on change de niveau
  return <Liste key={`${niveau.ressource}-${id}`} niveau={niveau} rang={rangParent + 1} parent={parent} parentId={id} chemin={chemin} />
}

interface PropsListe {
  niveau: Niveau
  rang: number
  parent?: Element
  parentId?: string
  chemin: Etape[]
}

function Liste({ niveau, rang, parent, parentId, chemin }: PropsListe) {
  const session = useSession()!
  const filtres = useFiltres()
  const [edition, setEdition] = useState<Element | 'nouveau' | null>(null)
  const requete = usePage<Element>(`/api/${niveau.ressource}`, {
    ...(niveau.parent && { [niveau.parent]: parentId }),
    q: filtres.lire('q'),
    statut: filtres.lire('statut'),
    page: filtres.lire('page'),
    sort: niveau.ressource === 'semestres' ? 'numero' : 'code',
  })
  const faculteId = rang === 1 ? parentId : parent?.faculteId
  const filiereId = rang === 3 ? parentId : parent?.filiereId
  const ajoutPermis = peutGerer(session, rang, faculteId, filiereId) && parent?.statut !== 'ARCHIVE'
  const enfant = NIVEAUX[rang + 1]

  return (
    <Page
      titre={parent ? nommer(parent) : 'Référentiel'}
      chemin={chemin}
      note={parent && <Statut valeur={parent.statut} />}
      actions={
        ajoutPermis && (
          <Bouton variante="encre" icone={<Plus aria-hidden />} onClick={() => setEdition('nouveau')}>
            {niveau.ajouter}
          </Bouton>
        )
      }
    >
      <h2>{niveau.pluriel}</h2>
      <div className="filtres">
        <FiltreTexte filtres={filtres} nom="q" libelle="Rechercher" />
        <FiltreListe filtres={filtres} nom="statut" libelle="Statut" options={[{ value: 'ACTIF', label: 'Actifs' }, { value: 'ARCHIVE', label: 'Archivés' }]} />
      </div>
      <Donnees requete={requete}>
        {(page) =>
          page.contenu.length === 0 ? (
            <Vide titre={filtres.lire('q') || filtres.lire('statut') ? 'Rien ne correspond à ces filtres.' : `Aucun élément : ${niveau.pluriel.toLowerCase()}.`}>
              {ajoutPermis && !filtres.lire('q') && <p>Commencez par « {niveau.ajouter} ».</p>}
            </Vide>
          ) : (
            <ul className="registre">
              {page.contenu.map((e) => (
                <li key={e.id}>
                  <span className="registre-code">{e.code}</span>
                  <span className="registre-principal">
                    {enfant ? <Link to={`/referentiel/${niveau.ressource}/${e.id}`}>{nommer(e)}</Link> : <strong>{nommer(e)}</strong>}
                    {niveau.resume && <span className="discret">{niveau.resume(e as never)}</span>}
                  </span>
                  <Statut valeur={e.statut} />
                  <span className="registre-actions">
                    {peutGerer(session, rang, rang === 0 ? e.id : e.faculteId, rang === 2 ? e.id : e.filiereId) && (
                      <ActionsElement niveau={niveau} element={e} modifier={() => setEdition(e)} />
                    )}
                  </span>
                </li>
              ))}
            </ul>
          )
        }
      </Donnees>
      {requete.data && <Pagination page={requete.data} filtres={filtres} />}
      {rang === 1 && parentId && <Arborescence faculte={parentId} />}

      {edition && (
        <FormulaireDialogue
          titre={edition === 'nouveau' ? niveau.ajouter : `Modifier « ${nommer(edition)} »`}
          ouvert
          fermer={() => setEdition(null)}
          champs={niveau.champs}
          initiales={edition === 'nouveau' ? {} : versValeurs(niveau.champs, edition)}
          action={edition === 'nouveau' ? 'Ajouter' : 'Enregistrer'}
          versEcriture={(v) =>
            edition === 'nouveau'
              ? {
                  methode: 'POST',
                  chemin: `/api/${niveau.ressource}`,
                  corps: { ...versCorps(niveau.champs, v), ...(niveau.parent && { [niveau.parent]: parentId }) },
                  succes: 'Ajout enregistré',
                }
              : { methode: 'PUT', chemin: `/api/${niveau.ressource}/${edition.id}`, corps: versCorps(niveau.champs, v), succes: 'Modification enregistrée' }
          }
        />
      )}
    </Page>
  )
}

function ActionsElement({ niveau, element: e, modifier }: { niveau: Niveau; element: Element; modifier: () => void }) {
  const actif = e.statut === 'ACTIF'
  const nom = nommer(e)
  return (
    <>
      <BoutonIcone libelle={`Modifier ${nom}`} onClick={modifier}>
        <Pencil />
      </BoutonIcone>
      <Confirmation
        declencheur={<BoutonIcone libelle={`${actif ? 'Archiver' : 'Réactiver'} ${nom}`}>{actif ? <Archive /> : <ArchiveRestore />}</BoutonIcone>}
        titre={`${actif ? 'Archiver' : 'Réactiver'} « ${nom} » ?`}
        consequence={
          actif
            ? `Cet élément (${niveau.singulier}) ne pourra plus être utilisé pour de nouveaux enregistrements. L'historique est conservé.`
            : `Cet élément (${niveau.singulier}) redeviendra utilisable.`
        }
        action={actif ? 'Archiver' : 'Réactiver'}
        variante={actif ? 'rouge' : 'encre'}
        ecriture={{
          methode: 'PATCH',
          chemin: `/api/${niveau.ressource}/${e.id}/statut`,
          corps: { statut: actif ? 'ARCHIVE' : 'ACTIF' },
          succes: actif ? 'Élément archivé' : 'Élément réactivé',
        }}
      />
    </>
  )
}

const ADRESSES: Record<string, string> = { FACULTE: 'facultes', DEPARTEMENT: 'departements', FILIERE: 'filieres', SEMESTRE: 'semestres' }

function Arborescence({ faculte }: { faculte: string }) {
  const requete = useLecture<Noeud>(`/api/facultes/${faculte}/arborescence`)
  return (
    <section>
      <h2>Vue d’ensemble</h2>
      <Donnees requete={requete}>{(racine) => <Branches noeuds={racine.enfants} />}</Donnees>
    </section>
  )
}

function Branches({ noeuds }: { noeuds: Noeud[] }) {
  if (noeuds.length === 0) return <p className="discret">Rien à ce niveau pour l’instant.</p>
  return (
    <ul className="arbre">
      {noeuds.map((n) => {
        const ressource = ADRESSES[n.type]
        const libelle = (
          <>
            {n.libelle} {n.code && <span className="discret">{n.code}</span>}
          </>
        )
        return (
          <li key={n.id} data-archive={n.statut === 'ARCHIVE' || undefined}>
            {ressource ? (
              <details open={n.type === 'DEPARTEMENT'}>
                <summary>{libelle}</summary>
                <Branches noeuds={n.enfants} />
                <Link to={`/referentiel/${ressource}/${n.id}`}>Ouvrir</Link>
              </details>
            ) : (
              <span>{libelle}</span>
            )}
          </li>
        )
      })}
    </ul>
  )
}


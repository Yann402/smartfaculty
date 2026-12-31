import { NavLink, Outlet, useOutletContext, useParams } from 'react-router'
import { useEcriture, useLecture } from '../../api/requetes'
import type { DetailEspace } from '../../api/types'
import { encadre } from '../../session/droits'
import { useSession } from '../../session/session'
import { Bouton, BoutonLien } from '../../ui/Bouton'
import { Confirmation } from '../../ui/Dialogue'
import { Donnees } from '../../ui/Etats'
import { compter } from '../../ui/format'
import { Page } from '../../ui/Page'
import { Statut } from '../../ui/Statut'

/** Espace d'un module : l'éditeur, le Studio IA et les versions partagent le même en-tête et les mêmes données. */
export function Espace() {
  const { id } = useParams()
  const session = useSession()!
  const requete = useLecture<DetailEspace>(`/api/modules-pedagogiques/${id}`)
  const chemin = [encadre(session) ? { libelle: 'Contenus', vers: '/espaces' } : { libelle: 'Mes enseignements', vers: '/mes-enseignements' }]
  const detail = requete.data

  if (!detail) {
    return (
      <Page titre="Espace pédagogique" chemin={chemin}>
        <Donnees requete={requete}>{() => null}</Donnees>
      </Page>
    )
  }
  return (
    <Page titre={detail.module.titre} chemin={chemin} note={<Avancement detail={detail} />} actions={<Cycle detail={detail} />}>
      <nav className="onglets" aria-label="Espace pédagogique">
        <NavLink to="." end>
          Contenu
        </NavLink>
        <NavLink to="studio">Studio IA</NavLink>
        <NavLink to="versions">Versions</NavLink>
      </nav>
      <Outlet context={detail} />
    </Page>
  )
}

export const useEspace = () => useOutletContext<DetailEspace>()

function Avancement({ detail: { module: m, elementsAReviser } }: { detail: DetailEspace }) {
  return (
    <>
      <Statut valeur={m.statut} />
      {m.versionPubliee > 0 && m.statut !== 'PUBLIE' && m.statut !== 'ARCHIVE' && <span>Les étudiants voient la version {m.versionPubliee}</span>}
      {elementsAReviser > 0 && <span className="a-relire">{compter(elementsAReviser, 'texte')} de l’IA à relire</span>}
    </>
  )
}

/** Brouillon, puis révision, puis publication : un seul bouton principal, celui de l'étape suivante. */
function Cycle({ detail: { module: m, elementsAReviser } }: { detail: DetailEspace }) {
  const envoi = useEcriture()
  const base = `/api/modules-pedagogiques/${m.id}`
  if (m.statut === 'ARCHIVE') return null
  return (
    <>
      <Confirmation
        declencheur={<Bouton variante="texte">Archiver</Bouton>}
        titre={`Archiver « ${m.titre} » ?`}
        consequence="Les étudiants n’y auront plus accès et le contenu ne pourra plus être modifié."
        action="Archiver"
        ecriture={{ methode: 'POST', chemin: `${base}/archivage`, succes: 'Contenu archivé' }}
      />
      {m.versionPubliee > 0 && <BoutonLien to={`/cours/${m.id}`}>Voir comme un étudiant</BoutonLien>}
      {m.statut === 'BROUILLON' && (
        <Bouton variante="encre" enCours={envoi.isPending} onClick={() => envoi.mutate({ methode: 'POST', chemin: `${base}/soumission`, succes: 'Contenu passé en révision' })}>
          Passer en révision
        </Bouton>
      )}
      {m.statut === 'EN_REVISION' && (
        <Confirmation
          declencheur={
            <Bouton variante="encre" disabled={elementsAReviser > 0} title={elementsAReviser > 0 ? 'Relisez d’abord tous les textes de l’IA' : undefined}>
              Publier
            </Bouton>
          }
          titre={`Publier la version ${m.versionPubliee + 1} ?`}
          consequence="Les étudiants de la filière verront immédiatement cette version, sans les corrigés."
          action="Publier"
          variante="encre"
          ecriture={{ methode: 'POST', chemin: `${base}/publication`, succes: 'Contenu publié' }}
        />
      )}
    </>
  )
}

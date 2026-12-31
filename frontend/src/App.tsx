import type { ReactElement } from 'react'
import { createBrowserRouter, Navigate, Outlet, useRouteError } from 'react-router'
import { Cadre } from './Cadre'
import { Accueil } from './pages/Accueil'
import { Affectations } from './pages/administration/Affectations'
import { Comptes } from './pages/administration/Comptes'
import { FicheProfesseur } from './pages/administration/FicheProfesseur'
import { ModelesIa } from './pages/administration/ModelesIa'
import { Professeurs } from './pages/administration/Professeurs'
import { Referentiel } from './pages/administration/Referentiel'
import { Supervision } from './pages/administration/Supervision'
import { TableauDeBord } from './pages/administration/TableauDeBord'
import { Editeur } from './pages/enseignant/Editeur'
import { Espace } from './pages/enseignant/Espace'
import { Espaces } from './pages/enseignant/Espaces'
import { MesEnseignements } from './pages/enseignant/MesEnseignements'
import { Studio } from './pages/enseignant/Studio'
import { Versions } from './pages/enseignant/Versions'
import { Cours } from './pages/etudiant/Cours'
import { Lecture } from './pages/etudiant/Lecture'
import { encadre, enseigne, estAdminGlobal, gereComptes, redige } from './session/droits'
import { useSession, type Session } from './session/session'
import { BoutonLien } from './ui/Bouton'
import { Vide } from './ui/Etats'
import { Page } from './ui/Page'

function Racine() {
  const session = useSession()
  return session ? <Cadre session={session} /> : <Accueil />
}

/** Première page utile selon le rôle. */
function Depart() {
  const session = useSession()!
  return <Navigate to={encadre(session) ? '/tableau-de-bord' : enseigne(session) ? '/mes-enseignements' : '/cours'} replace />
}

/** Évite d'ouvrir un écran inutile. La vraie protection est dans les services. */
function Reserve({ si }: { si: (s: Session) => boolean }) {
  return si(useSession()!) ? <Outlet /> : <Introuvable />
}

function Introuvable() {
  return (
    <Page titre="Page introuvable">
      <Vide titre="Cette page n’existe pas, ou votre rôle n’y donne pas accès.">
        <BoutonLien to="/">Retour à l’accueil</BoutonLien>
      </Vide>
    </Page>
  )
}

function Panne() {
  console.error(useRouteError())
  return (
    <main className="couverture">
      <div className="couverture-page">
        <h1>Page interrompue</h1>
        <p className="couverture-texte">Un problème empêche l’affichage. Vos données enregistrées ne sont pas touchées.</p>
        <a className="bouton bouton-encre" href="/">
          Recharger l’application
        </a>
      </div>
    </main>
  )
}

const reserve = (si: (s: Session) => boolean, ecrans: Record<string, ReactElement>) => ({
  element: <Reserve si={si} />,
  children: Object.entries(ecrans).map(([path, element]) => ({ path, element })),
})

export const routeur = createBrowserRouter([
  {
    element: <Racine />,
    errorElement: <Panne />,
    children: [
      { index: true, element: <Depart /> },
      reserve(encadre, {
        '/tableau-de-bord': <TableauDeBord />,
        '/referentiel': <Referentiel />,
        '/referentiel/:ressource/:id': <Referentiel />,
        '/professeurs': <Professeurs />,
        '/professeurs/:id': <FicheProfesseur />,
        '/affectations': <Affectations />,
        '/espaces': <Espaces />,
      }),
      reserve(gereComptes, { '/comptes': <Comptes /> }),
      reserve(estAdminGlobal, { '/modeles-ia': <ModelesIa />, '/supervision': <Supervision /> }),
      reserve(enseigne, { '/mes-enseignements': <MesEnseignements /> }),
      {
        element: <Reserve si={redige} />,
        children: [
          {
            path: '/espaces/:id',
            element: <Espace />,
            children: [
              { index: true, element: <Editeur /> },
              { path: 'studio', element: <Studio /> },
              { path: 'versions', element: <Versions /> },
            ],
          },
        ],
      },
      { path: '/cours', element: <Cours /> },
      { path: '/cours/:id', element: <Lecture /> },
      { path: '*', element: <Introuvable /> },
    ],
  },
])

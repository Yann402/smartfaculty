import { Bot, BookOpen, Building2, ClipboardList, Gauge, GraduationCap, LogOut, Menu, NotebookPen, Users, UserCog, Activity, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { useLecture } from './api/requetes'
import type { Compte } from './api/types'
import { encadre, enseigne, estAdminGlobal, gereComptes, LIBELLES_ROLES, redige } from './session/droits'
import { seDeconnecter, type Session } from './session/session'
import { Bouton, BoutonIcone } from './ui/Bouton'

const LIENS = [
  { vers: '/tableau-de-bord', libelle: 'Tableau de bord', icone: Gauge, si: encadre },
  { vers: '/mes-enseignements', libelle: 'Mes enseignements', icone: ClipboardList, si: enseigne },
  { vers: '/referentiel', libelle: 'Référentiel', icone: Building2, si: encadre },
  { vers: '/professeurs', libelle: 'Professeurs', icone: Users, si: encadre },
  { vers: '/affectations', libelle: 'Affectations', icone: GraduationCap, si: encadre },
  { vers: '/espaces', libelle: 'Contenus', icone: NotebookPen, si: encadre },
  { vers: '/cours', libelle: 'Cours publiés', icone: BookOpen, si: (s: Session) => !redige(s) },
  { vers: '/comptes', libelle: 'Comptes et rôles', icone: UserCog, si: gereComptes },
  { vers: '/modeles-ia', libelle: 'Modèles d’IA', icone: Bot, si: estAdminGlobal },
  { vers: '/supervision', libelle: 'Supervision', icone: Activity, si: estAdminGlobal },
]

/** La marge du cahier porte la navigation ; la page, à droite du trait rose, porte le travail. */
export function Cadre({ session }: { session: Session }) {
  const [ouvert, setOuvert] = useState(false)
  const { pathname } = useLocation()
  const moi = useLecture<Compte>('/api/comptes/moi')
  useEffect(() => {
    setOuvert(false)
    window.scrollTo(0, 0)
  }, [pathname])

  return (
    <div className="cahier">
      <a href="#contenu" className="evitement">
        Aller au contenu
      </a>
      <aside className="marge" data-ouvert={ouvert}>
        <div className="marge-tete">
          <Link to="/" className="marque">
            SmartFaculty
          </Link>
          <div className="marge-bascule">
            <BoutonIcone libelle={ouvert ? 'Fermer le menu' : 'Ouvrir le menu'} aria-expanded={ouvert} onClick={() => setOuvert(!ouvert)}>
              {ouvert ? <X /> : <Menu />}
            </BoutonIcone>
          </div>
        </div>
        <nav aria-label="Navigation principale" onClick={() => setOuvert(false)}>
          {LIENS.filter((l) => l.si(session)).map(({ vers, libelle, icone: Icone }) => (
            <NavLink key={vers} to={vers}>
              <Icone aria-hidden />
              <span>{libelle}</span>
            </NavLink>
          ))}
        </nav>
        <div className="marge-pied">
          <p>
            <strong>{moi.data?.nomAffiche ?? session.identifiant}</strong>
            <span>{session.roles.map((r) => LIBELLES_ROLES[r]).join(', ')}</span>
          </p>
          <Bouton variante="texte" icone={<LogOut aria-hidden />} onClick={() => void seDeconnecter()}>
            Se déconnecter
          </Bouton>
        </div>
      </aside>
      <main id="contenu" tabIndex={-1}>
        <Outlet />
      </main>
    </div>
  )
}

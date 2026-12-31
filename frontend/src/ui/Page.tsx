import { ChevronRight } from 'lucide-react'
import { Fragment, useEffect, type ReactNode } from 'react'
import { Link } from 'react-router'

export interface Etape {
  libelle: string
  vers: string
}

interface Props {
  titre: string
  chemin?: Etape[]
  note?: ReactNode
  actions?: ReactNode
  children: ReactNode
}

/** En-tête écrit sur une réglure Séyès, contenu en dessous sur papier blanc. */
export function Page({ titre, chemin = [], note, actions, children }: Props) {
  useEffect(() => {
    document.title = `${titre} | SmartFaculty`
  }, [titre])
  return (
    <>
      <header className="entete">
        {chemin.length > 0 && (
          <nav className="fil" aria-label="Emplacement">
            {chemin.map((e) => (
              <Fragment key={e.vers}>
                <Link to={e.vers}>{e.libelle}</Link>
                <ChevronRight aria-hidden />
              </Fragment>
            ))}
          </nav>
        )}
        <h1>{titre}</h1>
        {(note || actions) && (
          <div className="entete-bas">
            <div className="entete-note">{note}</div>
            {actions && <div className="actions">{actions}</div>}
          </div>
        )}
      </header>
      <div className="corps">{children}</div>
    </>
  )
}

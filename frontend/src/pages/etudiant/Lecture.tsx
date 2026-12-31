import { Link, useParams, useSearchParams } from 'react-router'
import { useLecture } from '../../api/requetes'
import type { Chapitre, VersionPubliee } from '../../api/types'
import { ACTIVITES } from '../../contenu/libelles'
import { Rendu } from '../../contenu/Rendu'
import { LienRessource, Reperes } from '../../contenu/Reperes'
import { BoutonLien } from '../../ui/Bouton'
import { Donnees } from '../../ui/Etats'
import { dateLongue } from '../../ui/format'
import { Page } from '../../ui/Page'

const CHEMIN = [{ libelle: 'Cours publiés', vers: '/cours' }]

export function Lecture() {
  const { id } = useParams()
  const requete = useLecture<VersionPubliee>(`/api/modules-pedagogiques/${id}/version-publiee`)
  const [parametres] = useSearchParams()
  const v = requete.data
  if (!v) {
    return (
      <Page titre="Cours" chemin={CHEMIN}>
        <Donnees requete={requete}>{() => null}</Donnees>
      </Page>
    )
  }
  const { chapitres, module: m } = v.contenu
  const rang = chapitres.findIndex((c) => c.id === parametres.get('chapitre'))
  const chapitre = chapitres[rang]
  return (
    <Page titre={m.titre} chemin={CHEMIN} note={`Version ${v.version}, publiée le ${dateLongue(v.date)}`}>
      <div className="editeur">
        <nav className="sommaire" aria-label="Sommaire du cours">
          <Link to="." aria-current={chapitre ? undefined : 'page'}>
            Présentation
          </Link>
          <ol>
            {chapitres.map((c, i) => (
              <li key={c.id}>
                <Link to={`?chapitre=${c.id}`} aria-current={i === rang ? 'page' : undefined}>
                  <span className="sommaire-numero">{i + 1}</span>
                  <span className="sommaire-titre">
                  <span>{c.titre}</span>
                </span>
                </Link>
                {i === rang && c.activites.length > 0 && (
                  <ul>
                    {c.activites.map((a) => (
                      <li key={a.id}>
                        <a href={`#${a.id}`}>{a.titre}</a>
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
          </ol>
        </nav>
        <article className="feuille">
          {chapitre ? (
            <LectureChapitre c={chapitre} />
          ) : (
            <>
              <h2>Présentation</h2>
              {m.description && <Rendu texte={m.description} />}
              <Reperes reperes={v.contenu} />
            </>
          )}
          <nav className="suite" aria-label="Chapitres voisins">
            {rang >= 0 && <BoutonLien to={rang > 0 ? `?chapitre=${chapitres[rang - 1].id}` : '.'}>Précédent</BoutonLien>}
            {chapitres[rang + 1] && (
              <BoutonLien variante="encre" to={`?chapitre=${chapitres[rang + 1].id}`}>
                {rang < 0 ? 'Commencer' : 'Chapitre suivant'}
              </BoutonLien>
            )}
          </nav>
        </article>
      </div>
    </Page>
  )
}

function LectureChapitre({ c }: { c: Chapitre }) {
  const duChapitre = c.ressources.filter((r) => !r.activiteId)
  return (
    <>
      <h2>{c.titre}</h2>
      {c.description && <Rendu texte={c.description} />}
      <Reperes reperes={{ ...c, ressources: duChapitre }} />
      {c.sections.filter((s) => s.contenu).map((s) => (
        <section key={s.id}>
          <h3>{s.titre}</h3>
          <Rendu texte={s.contenu} />
        </section>
      ))}
      {c.activites.map((a) => (
        <section key={a.id} id={a.id} className="activite">
          <h3>{a.titre}</h3>
          <p className="discret">
            {ACTIVITES[a.type]}
            {a.dureeMinutes && `, ${a.dureeMinutes} min`}
          </p>
          {a.consigne && <Rendu texte={a.consigne} />}
          <Rendu texte={a.contenu} />
          {c.ressources
            .filter((r) => r.activiteId === a.id)
            .map((r) => (
              <p key={r.id}>
                <LienRessource url={r.url} titre={r.titre} />
              </p>
            ))}
        </section>
      ))}
    </>
  )
}

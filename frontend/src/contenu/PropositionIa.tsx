import type { Proposition } from '../api/types'
import { Rendu } from './Rendu'

const lettre = (i: number) => String.fromCharCode(65 + i)

/** Prévisualisation d'une réponse de l'IA, avant toute insertion dans le cours. */
export function PropositionIa({ p }: { p: Proposition }) {
  return (
    <div className="proposition">
      {p.titre && <h3>{p.titre}</h3>}
      {p.description && <Rendu texte={p.description} />}
      {p.chapitres && (
        <ol className="plan">
          {p.chapitres.map((c, i) => (
            <li key={i}>
              <strong>{c.titre}</strong>
              <Rendu texte={c.description} />
              {!!c.sections?.length && (
                <ul>
                  {c.sections.map((s) => (
                    <li key={s}>{s}</li>
                  ))}
                </ul>
              )}
            </li>
          ))}
        </ol>
      )}
      {p.sections?.map((s, i) => (
        <section key={i}>
          <h4>{s.titre}</h4>
          <Rendu texte={s.contenu} />
        </section>
      ))}
      {p.dureeMinutes !== undefined && <p className="discret">Durée prévue : {p.dureeMinutes} min</p>}
      {p.consigne && <Rendu texte={p.consigne} />}
      {p.contenu && <Rendu texte={p.contenu} />}
      {p.questions && (
        <ol className="plan">
          {p.questions.map((q, i) => (
            <li key={i}>
              <Rendu texte={q.enonce} />
              <ul className="choix">
                {q.choix.map((c, n) => (
                  <li key={n} data-bon={n === q.bonneReponse || undefined}>
                    {lettre(n)}. {c}
                    {n === q.bonneReponse && ' (bonne réponse)'}
                  </li>
                ))}
              </ul>
              <Rendu texte={q.explication} />
            </li>
          ))}
        </ol>
      )}
      {p.elements && (
        <ul>
          {p.elements.map((e, i) => (
            <li key={i}>
              <strong>{e.libelle}</strong> {e.description}
            </li>
          ))}
        </ul>
      )}
      {p.corrige && (
        <details className="corrige">
          <summary>Corrigé, jamais montré aux étudiants</summary>
          <Rendu texte={p.corrige} />
        </details>
      )}
    </div>
  )
}

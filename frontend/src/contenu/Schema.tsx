import mermaid from 'mermaid'
import { useEffect, useId, useState } from 'react'

mermaid.initialize({
  startOnLoad: false,
  securityLevel: 'strict', // ni HTML ni script dans les schémas
  suppressErrorRendering: true,
  theme: 'base',
  themeVariables: {
    fontFamily: 'Atkinson Hyperlegible Next Variable, sans-serif',
    primaryColor: '#eef0fb',
    primaryBorderColor: '#27318b',
    primaryTextColor: '#1c2147',
    lineColor: '#27318b',
  },
})

/** Dessine un schéma Mermaid. S'il est invalide, on montre sa description plutôt qu'une page cassée. */
export default function Schema({ source }: { source: string }) {
  const id = 'schema' + useId().replace(/\W/g, '')
  const [image, setImage] = useState<string | null>(null)
  const [invalide, setInvalide] = useState(false)

  useEffect(() => {
    let actif = true
    mermaid
      .render(id, source)
      .then(({ svg }) => {
        if (!actif) return
        setImage(`data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`)
        setInvalide(false)
      })
      .catch(() => actif && setInvalide(true))
    return () => {
      actif = false
    }
  }, [id, source])

  if (invalide) {
    return (
      <figure className="bloc-code">
        <figcaption>Schéma illisible, voici sa description</figcaption>
        <pre>{source}</pre>
      </figure>
    )
  }
  // Affiché comme une image : même un SVG piégé ne pourrait rien exécuter
  return image ? <img className="schema" src={image} alt={`Schéma : ${source}`} /> : <p className="discret">Dessin du schéma…</p>
}

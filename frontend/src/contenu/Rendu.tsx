import { lazy, Suspense } from 'react'

// Markdown, KaTeX et Mermaid ne sont téléchargés que par les écrans qui affichent du contenu
const TexteRiche = lazy(() => import('./TexteRiche'))

export function Rendu({ texte }: { texte: string }) {
  return (
    <Suspense fallback={<p className="discret">Chargement du texte…</p>}>
      <TexteRiche texte={texte} />
    </Suspense>
  )
}

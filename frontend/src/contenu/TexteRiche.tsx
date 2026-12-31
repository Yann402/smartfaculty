import { lazy, Suspense } from 'react'
import Markdown, { type Components } from 'react-markdown'
import rehypeKatex from 'rehype-katex'
import remarkGfm from 'remark-gfm'
import remarkMath from 'remark-math'
import 'katex/dist/katex.min.css'

const Schema = lazy(() => import('./Schema'))

const COMPOSANTS: Components = {
  // Les titres du contenu s'intègrent sous ceux de la page
  h1: 'h4',
  h2: 'h4',
  h3: 'h5',
  // Une adresse interdite arrive vide : il ne reste que le texte du lien
  a: ({ href, children }) =>
    href ? (
      <a href={href} target="_blank" rel="noopener noreferrer">
        {children}
      </a>
    ) : (
      <>{children}</>
    ),
  // Une image distante révélerait la lecture à un tiers : on propose le lien
  img: ({ src, alt }) => (
    <a href={typeof src === 'string' ? src : undefined} target="_blank" rel="noopener noreferrer">
      Image : {alt || 'ouvrir'}
    </a>
  ),
  table: ({ children }) => (
    <div className="defile">
      <table>{children}</table>
    </div>
  ),
  pre: ({ children }) => <>{children}</>,
  code: ({ className, children }) => {
    const texte = String(children)
    const langue = /language-([\w+#-]+)/.exec(className ?? '')?.[1]
    if (langue === 'mermaid') {
      return (
        <Suspense fallback={<p className="discret">Dessin du schéma…</p>}>
          <Schema source={texte} />
        </Suspense>
      )
    }
    if (!langue && !texte.includes('\n')) return <code>{texte}</code>
    return (
      <figure className="bloc-code">
        {langue && <figcaption>{langue}</figcaption>}
        <pre tabIndex={0}>
          <code>{texte.replace(/\n$/, '')}</code>
        </pre>
      </figure>
    )
  },
}

/**
 * Affichage sûr des contenus, IA comprise : le HTML reste du texte, le code n'est jamais exécuté,
 * react-markdown écarte les liens javascript: et KaTeX refuse les commandes à risque (trust: false).
 */
export default function TexteRiche({ texte }: { texte: string }) {
  return (
    <div className="prose">
      <Markdown
        remarkPlugins={[remarkGfm, remarkMath]}
        rehypePlugins={[[rehypeKatex, { trust: false, throwOnError: false, strict: 'ignore' }]]}
        components={COMPOSANTS}
      >
        {texte}
      </Markdown>
    </div>
  )
}

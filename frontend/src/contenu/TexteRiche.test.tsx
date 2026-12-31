import { cleanup, render } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import TexteRiche from './TexteRiche'

afterEach(cleanup)

const html = (texte: string) => render(<TexteRiche texte={texte} />).container

describe('contenu généré', () => {
  it('n’interprète ni HTML ni lien javascript', () => {
    const c = html('<script>alert(1)</script> <img src=x onerror=alert(1)>\n\n[clic](javascript:alert(1))')
    expect(c.querySelector('script, img, a')).toBeNull()
    expect(c.textContent).toContain('<script>alert(1)</script>')
  })

  it('ne charge aucune image distante', () => {
    const c = html('![schéma](https://exemple.test/a.png)')
    expect(c.querySelector('img')).toBeNull()
    expect(c.querySelector('a')?.getAttribute('href')).toBe('https://exemple.test/a.png')
  })

  it('affiche équations, code et tableaux', () => {
    const c = html('$x^2$\n\n```python\nprint(1)\n```\n\n| a | b |\n|---|---|\n| 1 | 2 |')
    expect(c.querySelector('.katex')).not.toBeNull()
    expect(c.querySelector('pre')?.textContent).toBe('print(1)')
    expect(c.querySelectorAll('td')).toHaveLength(2)
  })

  it('neutralise les commandes KaTeX dangereuses', () => {
    expect(html('$\\href{javascript:alert(1)}{x}$').querySelector('a')).toBeNull()
  })
})

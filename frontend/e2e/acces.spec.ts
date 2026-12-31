import AxeBuilder from '@axe-core/playwright'
import { expect, test } from '@playwright/test'
import { connecter, menu } from './outils'

test('chaque rôle ne voit que ses écrans', async ({ page }) => {
  await connecter(page, 'etud.mia')
  const liens = page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link')
  await expect(liens).toHaveText(['Cours publiés'])
  await page.goto('/comptes')
  await expect(page.getByRole('heading', { name: 'Page introuvable' })).toBeVisible()
})

test('la session survit à un rechargement, sans jeton enregistré dans le navigateur', async ({ page }) => {
  await connecter(page, 'admin')
  await menu(page, 'Professeurs')
  await page.reload()
  await expect(page.getByRole('heading', { level: 1, name: 'Professeurs' })).toBeVisible()
  const stockage = await page.evaluate(() => JSON.stringify([{ ...localStorage }, { ...sessionStorage }]))
  expect(stockage).not.toContain('access_token')
})

test('un formulaire incomplet explique chaque erreur et se ferme au clavier', async ({ page }) => {
  await connecter(page, 'admin')
  await menu(page, 'Référentiel')
  const ouvrir = page.getByRole('button', { name: 'Ajouter une faculté' })
  await ouvrir.press('Enter')
  await page.getByRole('button', { name: 'Ajouter', exact: true }).press('Enter')
  await expect(page.getByRole('alert')).toHaveCount(3)
  await expect(page.getByLabel('Code')).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(ouvrir).toBeFocused()
})

test('les écrans respectent les règles d’accessibilité WCAG AA', async ({ page }) => {
  const controler = async () => expect((await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze()).violations).toEqual([])
  await page.goto('/')
  await page.getByRole('button', { name: 'Se connecter' }).waitFor()
  await controler()
  await connecter(page, 'admin')
  for (const ecran of ['Tableau de bord', 'Référentiel', 'Professeurs', 'Affectations', 'Contenus', 'Comptes et rôles', 'Modèles d’IA', 'Supervision']) {
    await menu(page, ecran)
    await expect(page.getByRole('heading', { level: 1, name: ecran })).toBeVisible()
    await expect(page.getByRole('status')).toHaveCount(0)
    await controler()
  }
})

test('sur téléphone, le menu s’ouvre et rien ne dépasse', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 })
  await connecter(page, 'admin')
  for (const ecran of ['Affectations', 'Modèles d’IA', 'Référentiel']) {
    await page.getByRole('button', { name: 'Ouvrir le menu' }).click()
    await menu(page, ecran)
    await expect(page.getByRole('heading', { level: 1, name: ecran })).toBeVisible()
    await expect(page.locator('.corps').locator('table, .registre').first()).toBeVisible() // mesurer une fois les données affichées
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(360)
  }
})

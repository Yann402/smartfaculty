import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { expect, type Page } from '@playwright/test'

/** Les mots de passe viennent du .env du projet : aucun n'est écrit dans les tests. */
function motDePasse(nom: 'ADMIN_PASSWORD' | 'DEMO_PASSWORD') {
  const env = readFileSync(fileURLToPath(new URL('../../.env', import.meta.url)), 'utf8')
  const valeur = new RegExp(`^${nom}=(.*)$`, 'm').exec(env)?.[1].trim()
  if (!valeur) throw new Error(`${nom} est absent du fichier .env`)
  return valeur
}

export async function connecter(page: Page, utilisateur: string) {
  await page.goto('/')
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await page.getByLabel('Nom d\'utilisateur').fill(utilisateur)
  await page.getByLabel('Mot de passe').fill(motDePasse(utilisateur === 'admin' ? 'ADMIN_PASSWORD' : 'DEMO_PASSWORD'))
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page.locator('.marge')).toBeVisible()
}

export async function deconnecter(page: Page) {
  await page.getByRole('button', { name: 'Se déconnecter' }).click()
  await expect(page.getByRole('button', { name: 'Se connecter' })).toBeVisible()
}

export const menu = (page: Page, nom: string) => page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link', { name: nom }).click()

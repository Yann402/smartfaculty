import { expect, test, type Page } from '@playwright/test'
import { connecter, deconnecter, menu } from './outils'

/** Le scénario fil rouge du cahier des charges, du module créé jusqu'à la lecture par l'étudiant. */
test('un module est créé, affecté, rédigé avec l’IA, relu, publié puis lu', async ({ page }) => {
  const code = `E${Date.now().toString(36).toUpperCase()}`
  const intitule = `Réseaux profonds ${code}`

  await test.step('L’administrateur crée le module et y affecte l’enseignante', async () => {
    await connecter(page, 'admin')
    await menu(page, 'Référentiel')
    for (const lien of ['Faculté des Sciences et Techniques', 'Informatique', 'Master Intelligence Artificielle', 'Semestre 3']) {
      await page.locator('.registre').getByRole('link', { name: lien }).click()
      await expect(page.getByRole('heading', { level: 1, name: lien })).toBeVisible()
    }
    await page.getByRole('button', { name: 'Ajouter un module' }).click()
    for (const [champ, valeur] of [['Code', code], ['Intitulé', intitule], ['Crédits', '4'], ['Heures de cours', '20'], ['Heures de TD', '10'], ['Heures de TP', '10']]) {
      await page.getByLabel(champ, { exact: true }).fill(valeur)
    }
    await page.getByRole('button', { name: 'Ajouter', exact: true }).click()
    await expect(page.getByText(intitule)).toBeVisible()

    await menu(page, 'Affectations')
    await affecter(page, intitule)
    await expect(page.getByRole('row', { name: intitule })).toContainText('Active')
  })

  await test.step('La même affectation est refusée une seconde fois', async () => {
    await affecter(page, intitule, false)
    await expect(page.getByRole('dialog').getByRole('alert')).toBeVisible()
    await page.getByRole('button', { name: 'Annuler', exact: true }).click()
    await deconnecter(page)
  })

  await test.step('L’enseignante demande un plan, puis un quiz, à l’IA', async () => {
    await connecter(page, 'prof.alaoui')
    // En V2, le droit arrive par événement : la page est relue jusqu'à ce qu'il soit là
    const ligne = page.getByRole('listitem').filter({ hasText: intitule })
    await expect(async () => {
      await page.reload()
      await ligne.getByRole('button', { name: 'Préparer le cours' }).click({ timeout: 4_000 })
      await expect(page.getByRole('link', { name: 'Studio IA' })).toBeVisible({ timeout: 4_000 })
    }).toPass()
    await generer(page, 'Plan du cours')
    await page.getByRole('navigation', { name: 'Sommaire du cours' }).getByRole('link', { name: /Introduction/ }).click()
    await generer(page, 'Quiz')
    await expect(page.getByText('Écrit par l’IA, à relire').first()).toBeVisible()
  })

  await test.step('La publication attend la relecture de tous les textes de l’IA', async () => {
    await page.getByRole('button', { name: 'Passer en révision' }).click()
    await expect(page.getByRole('button', { name: 'Publier' })).toBeDisabled()
    const chapitres = page.getByRole('navigation', { name: 'Sommaire du cours' }).locator('ol > li > a')
    for (let i = 0; i < (await chapitres.count()); i++) {
      await chapitres.nth(i).click()
      const relire = page.getByRole('button', { name: 'J’ai relu' })
      await expect(relire.first()).toBeVisible()
      for (let reste = await relire.count(); reste > 0; reste--) {
        await relire.first().click()
        await expect(relire).toHaveCount(reste - 1)
      }
    }
    await page.getByRole('button', { name: 'Publier' }).click()
    await page.getByRole('alertdialog').getByRole('button', { name: 'Publier' }).click()
    await expect(page.locator('.entete')).toContainText('Publié')
    await deconnecter(page)
  })

  await test.step('L’étudiant lit la version publiée, sans corrigé', async () => {
    await connecter(page, 'etud.mia')
    await page.getByRole('link', { name: intitule }).click()
    await page.getByRole('link', { name: 'Commencer' }).click()
    await expect(page.getByRole('heading', { name: /Quiz/ })).toBeVisible()
    await expect(page.getByText(/corrigé/i)).toHaveCount(0)
  })
})

async function affecter(page: Page, intitule: string, attendu = true) {
  await page.getByRole('button', { name: 'Affecter un professeur' }).click()
  const fenetre = page.getByRole('dialog')
  await fenetre.getByLabel('Module', { exact: true }).fill(intitule)
  await page.getByRole('option', { name: intitule }).click()
  await fenetre.getByLabel('Professeur', { exact: true }).fill('Alaoui')
  await page.getByRole('option', { name: /Alaoui/ }).click()
  await fenetre.getByLabel('Volume en heures').fill('20')
  await fenetre.getByRole('button', { name: 'Affecter' }).click()
  if (attendu) await expect(fenetre).toBeHidden()
}

async function generer(page: Page, contenu: string) {
  await page.getByRole('link', { name: 'Studio IA' }).click()
  await page.getByLabel('Contenu', { exact: true }).selectOption({ label: contenu })
  await page.getByLabel('Modèle').selectOption({ label: 'Simulé (hors ligne)' }) // gratuit et prévisible
  await page.getByRole('button', { name: 'Demander à l’IA' }).click()
  await expect(page.locator('.reponse-tete')).toContainText(contenu)
  await page.getByRole('button', { name: 'Insérer dans le brouillon' }).click()
  await expect(page.getByRole('navigation', { name: 'Sommaire du cours' })).toBeVisible()
}

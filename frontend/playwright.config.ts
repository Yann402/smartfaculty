import { defineConfig } from '@playwright/test'

/** Parcours complets sur la pile démarrée avec Docker Compose (V1 ou V2, sans rien changer ici). */
export default defineConfig({
  testDir: 'e2e',
  timeout: 120_000,
  expect: { timeout: 15_000 },
  workers: 1, // les parcours partagent les mêmes comptes de démonstration
  reporter: [['list'], ['html', { open: 'never' }]],
  use: { baseURL: 'http://localhost:3000', locale: 'fr-FR', trace: 'retain-on-failure' },
})

import '@fontsource-variable/atkinson-hyperlegible-next'
import '@fontsource-variable/playwrite-fr-moderne'
import './styles.css'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router'
import { Toaster } from 'sonner'
import { creerClient } from './api/requetes'
import { routeur } from './App'
import { demarrerSession } from './session/session'

if (await demarrerSession()) {
  // L'adresse a pu changer au retour de la connexion : le routeur la relit
  await routeur.navigate(window.location.pathname + window.location.search, { replace: true })
  createRoot(document.getElementById('racine')!).render(
    <StrictMode>
      <QueryClientProvider client={creerClient()}>
        <RouterProvider router={routeur} />
        <Toaster position="bottom-right" toastOptions={{ className: 'avis' }} />
      </QueryClientProvider>
    </StrictMode>,
  )
}

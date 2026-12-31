# Frontend React

React 19, TypeScript, Vite, React Router, TanStack Query, Base UI (composants accessibles). Code dans `frontend/`.

## Principes

- **Une seule adresse d'API : la passerelle.** Seule la connexion passe par security-service. Rien n'indique dans le code
  si la version 1 ou 2 tourne : les mêmes tests Playwright passent sur les deux.
- **Les droits affichés ne protègent rien.** `session/droits.ts` évite de proposer une action qui serait refusée ; ce sont
  les services qui décident.
- **Chargement, erreur, liste vide** : le composant `Donnees` traite ces trois cas pour toutes les pages.

## Écrans

| Rôle | Écrans |
|---|---|
| Administrateurs, coordinateur | Tableau de bord, référentiel et arborescence, professeurs, affectations, contenus ; comptes (administrateurs) ; modèles d'IA et supervision (administrateur global) |
| Enseignant | Mes enseignements et ma charge, éditeur, Studio IA, versions |
| Étudiant | Cours publiés, lecture par chapitre et activité |

## Connexion

Authorization Code + PKCE. Les jetons restent **en mémoire** : rien dans localStorage ni dans les cookies de l'application.
Après un rechargement, ou un peu avant les 15 minutes du jeton, une fenêtre cachée demande un nouveau jeton avec
`prompt=none`. Si la session de security-service est terminée, la réponse est `login_required` et la page d'accueil s'affiche.

## Contenus de l'IA

- Le HTML reste du texte, les liens `javascript:` disparaissent, aucune image distante n'est chargée.
- KaTeX tourne sans commande de confiance ; Mermaid est affiché comme une image, donc incapable d'exécuter un script.
- La politique CSP de nginx n'autorise que nos propres scripts.
- Un trait pointillé marque ce que l'IA a écrit et que personne n'a relu. « Publier » reste bloqué jusque-là.

## Choix visuels

Le cahier d'école français : réglure Séyès pour les titres, trait de marge rose, encre violette, surligneur pour la page
courante. Les animations suivent le skill d'Emil Kowalski : seulement en réponse à une action, moins de 300 ms, et réduites
si le système le demande. La navigation, utilisée sans cesse, n'est pas animée.

## Développer

```powershell
cd frontend
npm ci
npm run dev      # http://localhost:5173, avec le reste démarré par Docker Compose
npm test         # tests unitaires
npm run lint
npx playwright install chromium   # la première fois
npm run e2e      # parcours complets sur http://localhost:3000
```

# Fiche de soutenance, phase 5

| Question | Réponse courte | Où regarder |
|---|---|---|
| Pourquoi garder le jeton en mémoire ? | Un script malveillant ne le trouve ni dans localStorage ni dans un cookie lisible. Au rechargement, la session de security-service en redonne un. | `session/session.ts` |
| Que se passe-t-il quand le jeton expire ? | Il est renouvelé avant. Si un 401 arrive quand même, l'appel est rejoué une fois avec un nouveau jeton. | `api/client.ts` |
| À quoi sert TanStack Query ? | Il garde les réponses, évite les doubles demandes et relit l'écran après une modification. | `api/requetes.ts` |
| Le frontend sait-il quelle version tourne ? | Non. Les contrats REST sont identiques ; les mêmes parcours passent sur les deux. | `e2e/` |
| Cacher un bouton, est-ce de la sécurité ? | Non, c'est du confort. Le service refuse avec 403. | `session/droits.ts`, `Acces.java` |
| Comment empêcher l'IA d'injecter du code ? | HTML affiché comme du texte, liens filtrés, schémas en image, CSP. | `contenu/TexteRiche.tsx`, tests associés |
| Pourquoi deux traces en V2 ? | L'outbox envoie l'événement après la requête. Le correlationId les relie. | `RelaisOutbox`, `TracesConfig` |
| Que veut dire p95 ? | 95 % des demandes ont été plus rapides que cette valeur. | `07-comparatif-v1-v2.md` |
| Pourquoi la V2 est-elle plus rapide ? | Deux appels réseau de moins par affectation. | idem |
| Quel est son défaut ? | Les données peuvent avoir un court retard, et il y a plus de pièces à surveiller. | idem |

## Défauts trouvés grâce au vrai navigateur

- security-service ajoutait un second en-tête CORS : les scripts Python ne le voyaient pas, le navigateur refusait la réponse.
- `prompt=none` renvoyait une page de connexion au lieu de `login_required`.
- Noter une relecture ramenait le cours en brouillon : c'est le test Playwright qui l'a montré.

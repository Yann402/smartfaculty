# Recette

Les neuf critères du cahier des charges, et comment les revérifier.

| Critère | Comment le vérifier |
|---|---|
| Les neuf services et le frontend démarrent avec Docker Compose | `docker compose up -d --build`, puis `docker compose ps` |
| Un administrateur crée faculté, filière, semestre et module | Interface, écran Référentiel ; `npm run e2e` |
| Affectation valide créée, doublon refusé, dans les deux versions | `scenario_phase2.py` (V1), `scenario_phase3.py` (V2), `npm run e2e` |
| Panne du professeur : aucune affectation non vérifiée en V1 | `scenario_phase2.py`, [comparatif](07-comparatif-v1-v2.md) |
| Projections : reprise après interruption, doublons sans effet | `scenario_phase3.py`, tests `mvn verify` |
| Droits inter-facultés et JWT, en Java et .NET | `mvn verify`, `dotnet test`, `scenario_phase4.py` |
| Deux fournisseurs LLM configurables, adaptateur simulé | Écran Modèles d'IA, tests d'ai-service |
| Contenu généré, relu, publié ; brouillons invisibles pour l'étudiant | `npm run e2e` |
| API, événements, démarrage, tests et comparatif documentés | `docs/`, `contracts/`, README |

## Écarts assumés

- **Pas de refresh token** pour le navigateur : le renouvellement passe par la session de security-service (`prompt=none`).
  Un jeton de longue durée n'a donc jamais à être protégé dans le navigateur.
- **Services .NET joints par le DNS de Docker**, pas par Eureka : c'est le choix initial prévu par le cahier des charges.
- **Traces gardées en mémoire** et un seul broker Kafka : suffisant en développement.
- **HTTPS** : prévu en production, absent en local.

# Infrastructure, sécurité et résilience

## 1. Vue d'ensemble

```mermaid
flowchart TB
  N[Navigateur / Swagger] -->|JWT| G[gateway-service]
  N -->|OIDC + PKCE| S[security-service]
  G -->|lb://| F[filiere-service]
  G -->|lb://| P[professeur-service]
  G -->|lb://| E[enseignement-service]
  G -->|lb://| S
  E -->|Feign + JWT de l'utilisateur| F
  E -->|Feign + JWT de l'utilisateur| P
  D[(Eureka)] -.adresses.-> G & E
  C[(Config Server)] -.configuration.-> G & S & F & P & E
  S -.clés publiques.-> G & F & P & E
```

## 2. Connexion

```mermaid
sequenceDiagram
  participant N as Navigateur
  participant S as security-service
  participant G as Passerelle
  participant M as Microservice
  N->>S: /oauth2/authorize + code_challenge
  S-->>N: page de connexion, puis code à usage unique
  N->>S: /oauth2/token + code + code_verifier
  S-->>N: JWT signé RS256, 15 min
  N->>G: requête + Bearer JWT
  G->>G: signature, expiration, issuer, audience
  G->>M: requête + JWT + X-Correlation-Id
  M->>M: revérifie le JWT, puis rôle et périmètre
  M-->>N: réponse
```

Contenu du jeton : `sub`, `roles`, `facultes`, `filieres`, `professeur_id`, `aud`, `iss`, `exp`.

## 3. Droits appliqués

| Opération | Admin global | Admin faculté | Coordinateur | Enseignant | Étudiant |
|---|---|---|---|---|---|
| Lire le référentiel | oui | oui | oui | oui | oui |
| Gérer les facultés | oui | non | non | non | non |
| Gérer départements et filières | oui | sa faculté | non | non | non |
| Gérer semestres et modules | oui | sa faculté | sa filière | non | non |
| Lire les professeurs | oui | sa faculté | sa faculté | sa fiche | non |
| Gérer les professeurs | oui | sa faculté | non | non | non |
| Gérer les affectations | oui | sa faculté | sa filière | non | non |
| Lire les affectations | oui | sa faculté | sa filière | les siennes | non |
| Gérer les comptes | oui | sa faculté, sauf rôles admin | non | non | non |

## 4. Résilience

| Mécanisme | Réglage | Fichier |
|---|---|---|
| Délais Feign | connexion 1 s, lecture 2 s | `config-repository/enseignement-service.yml` |
| Circuit Breaker | 10 appels observés, 5 minimum, 50 % d'échecs, 10 s ouvert, 3 essais | idem |
| Cloison (Bulkhead) | 20 appels simultanés par service distant | idem |
| Circuit Breaker de la passerelle | mêmes seuils, repli 503 | `config-repository/gateway-service.yml` |
| Limitation | 300 requêtes par minute et par utilisateur | `LIMITE_REQUETES` |

Un 404 distant ne compte pas comme un échec : le service a répondu. Il n'y a pas de valeur de repli pour la création.
État des circuits : `GET /supervision/circuits` (administrateur global).

## 5. Résultats observés

Mesures d'une exécution de `tests/scenario_phase2.py` (conteneur de développement, 2 processeurs, 8 Go) :

- professeur-service arrêté : environ 1,1 s par refus circuit fermé, puis 0,04 à 0,10 s circuit ouvert ;
- aucune affectation créée pendant la panne ;
- deux instances de filiere-service : 10 requêtes réparties 5 / 5.

## 6. Choix et limites

- **Pas de refresh token** : le serveur n'en délivre pas aux clients publics. Le renouvellement passera par la session
  de connexion (30 min), sans nouvelle saisie du mot de passe.
- **Compte désactivé** : aucun nouveau jeton, mais un jeton déjà émis reste valable jusqu'à 15 minutes.
- **Clé de signature** conservée dans le volume `cles-jwt`, jamais dans Git.
- **HTTP en local** : HTTPS est nécessaire en production (`COOKIE_SECURISE=true`).
- **Limitation de débit en mémoire** : à partager (Redis) si la passerelle a plusieurs instances.
- **Eureka et Config Server sans authentification** : accessibles seulement sur le réseau Docker et, pour Eureka, sur 127.0.0.1.
- **Dépôt de configuration** : en local, `config-repository/` est commité dans un dépôt Git créé au démarrage.

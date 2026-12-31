# Fiche de soutenance : phase 2

## À savoir expliquer en une phrase

| Question probable | Réponse |
|---|---|
| À quoi sert Eureka ? | C'est l'annuaire : les services s'y inscrivent, on les appelle par leur nom et non par leur adresse. |
| Que signifie `lb://filiere-service` ? | La passerelle demande les instances à Eureka et répartit les appels entre elles. |
| Pourquoi une passerelle ? | Un seul point d'entrée : routage, CORS, contrôle du JWT, limitation, erreurs uniformes. |
| Pourquoi revérifier le JWT dans chaque service ? | On ne fait pas confiance au réseau interne, et seul le service connaît le périmètre métier. |
| Pourquoi RS256 et plus un secret partagé ? | Seul security-service peut signer ; les autres ne possèdent que la clé publique. |
| À quoi sert PKCE ? | Un code volé est inutilisable sans le `code_verifier` gardé par le navigateur. |
| Que contient le jeton ? | Identité, rôles, facultés, filières, audience, expiration. Il est signé, pas chiffré. |
| Pourquoi transmettre le JWT avec Feign ? | Le service appelé applique les droits de l'utilisateur réel. |
| Les trois états du Circuit Breaker ? | CLOSED : les appels passent. OPEN : ils sont bloqués. HALF_OPEN : quelques essais décident. |
| Que gagne-t-on quand il est ouvert ? | Un refus en quelques dizaines de millisecondes au lieu d'une seconde d'attente. |
| Pourquoi pas de fallback à la création ? | Une valeur inventée créerait une affectation non vérifiée. |
| À quoi sert Config Server ? | Changer un seuil ou une adresse sans recompiler, avec un historique Git et des profils. |

## Fichiers à lire avant l'oral, dans cet ordre

1. `gateway-service/src/main/resources/application.yml` : les routes
2. `enseignement/feign/AppelProtege.java` : Circuit Breaker et cloison
3. `filiere/securite/Acces.java` : rôle et périmètre
4. `security/oidc/OidcConfig.java` : méthodes `clients` et `contenuDesJetons`
5. `config-repository/enseignement-service.yml` : les seuils

## Démonstration (5 minutes)

1. Eureka (8761) : montrer les services inscrits.
2. Swagger : se connecter avec `admin.feg`, créer un département dans la faculté FST, obtenir **403**.
3. `docker compose stop professeur-service`, se connecter avec `admin`, tenter 6 affectations : 503, puis `CIRCUIT_OUVERT`.
4. `GET /supervision/circuits` avec un jeton d'administrateur : état OPEN.
5. `docker compose start professeur-service` : la création refonctionne.

Tout se rejoue avec `python tests/scenario_phase2.py --instances`.

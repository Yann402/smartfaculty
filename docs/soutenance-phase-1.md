# Fiche de soutenance : phase 1

## À savoir expliquer en une phrase

| Question probable | Réponse |
|---|---|
| Pourquoi une base par service ? | Chaque service évolue et tombe seul. Les utilisateurs PostgreSQL ne peuvent pas ouvrir la base des autres. |
| Pourquoi pas de clé étrangère vers `module_id` ? | Le module est dans une autre base. On le vérifie par API (V1) ou par projection (V2). |
| Pourquoi des UUID ? | Uniques sans coordination entre services, et non devinables comme 1, 2, 3. |
| Que fait OpenFeign ? | Il transforme une interface Java annotée en client HTTP. |
| Que se passe-t-il si professeur-service est arrêté ? | 503 et aucune création : on ne valide jamais une information incertaine. |
| Différence entre 404 et 503 ici ? | 404 : le service a répondu « n'existe pas ». 503 : on n'a pas pu savoir. |
| Pourquoi `ReferentielPort` ? | Pour passer de Feign à Kafka sans toucher aux règles métier. |
| Pourquoi l'appel Feign est-il hors transaction ? | Pour ne pas bloquer une connexion à la base pendant un appel réseau. |
| Pourquoi vérifier le doublon deux fois ? | Le code donne un message clair, l'index SQL protège contre deux requêtes simultanées. |
| Pourquoi `coalesce(groupe, '')` dans l'index ? | En SQL, deux NULL ne sont pas égaux : sans cela, les doublons sans groupe passeraient. |
| Pourquoi Flyway et `ddl-auto: validate` ? | Le schéma est versionné et reproductible. Hibernate vérifie sans rien modifier. |

## Fichiers à lire avant l'oral, dans cet ordre

1. `enseignement/service/EnseignementService.java` : méthode `creer`
2. `enseignement/domaine/Enseignement.java` : méthode `appliquer`
3. `enseignement/feign/AppelProtege.java` : méthode `executer`
4. `enseignement-service/src/main/resources/db/migration/V1__enseignement.sql`
5. `EnseignementFeignIntegrationTest.java` : les scénarios de panne

## Démonstration (3 minutes)

Depuis la phase 2, tout passe par http://localhost:8080/swagger-ui.html : choisir le service en haut à droite,
puis **Authorize** avec le compte `admin`.

1. « Enseignements » : créer une affectation Deep Learning / Alaoui, obtenir 201.
2. Renvoyer la même requête : 409 `DOUBLON`.
3. `docker compose stop professeur-service`, changer le type en TD : 503.
4. `docker compose start professeur-service`, attendre l'état healthy, renvoyer : 201.
5. Montrer la charge horaire, puis l'arborescence de la faculté dans « Référentiel ».

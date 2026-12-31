# Fiche de soutenance : phase 3

## À savoir expliquer en une phrase

| Question probable | Réponse |
|---|---|
| Quel problème Kafka résout-il ici ? | En V1, si professeur-service tombe, on ne peut plus affecter. En V2, on valide sur une copie locale. |
| Qu'est-ce qu'une projection ? | Une copie locale, réduite au nécessaire, des données d'un autre service. Ce n'est pas la source de vérité. |
| Pourquoi une outbox ? | Écrire en base puis envoyer à Kafka, ce sont deux opérations : une panne entre les deux perdrait l'événement. |
| Pourquoi un consommateur idempotent ? | Kafka peut livrer deux fois le même message ; le second ne doit rien changer. |
| Deux protections, pourquoi ? | `eventId` élimine les doublons, `aggregateVersion` élimine les messages en retard. |
| Pourquoi la clé `aggregateId` ? | Même clé, même partition, donc ordre garanti pour un même module ou professeur. |
| Qu'est-ce qu'un DLT ? | Le topic où vont les messages impossibles à traiter, pour ne pas bloquer les suivants. |
| Qu'est-ce que la cohérence éventuelle ? | La copie rattrape la source avec un léger retard. On accepte ce retard et on le mesure. |
| Que faire si un professeur est désactivé trop tard ? | L'affectation passe en `A_REEXAMINER` et un administrateur décide. |
| Qu'est-ce que le consumer lag ? | Le nombre de messages publiés mais pas encore traités. |
| Kafka est-il un microservice ? | Non, c'est un broker : un composant technique. |
| Pourquoi ne pas tout faire en Kafka ? | Plus complexe : broker, projections, doublons, rejeu. En V1, la lecture est directe et toujours à jour. |

## Fichiers à lire avant l'oral, dans cet ordre

1. `enseignement/domaine/ReferentielPort.java`, puis ses deux implémentations
2. `filiere/service/ModuleService.java` : méthode `enregistrer`
3. `filiere/evenements/RelaisOutbox.java`
4. `enseignement/projections/TraitementEvenements.java`
5. `enseignement/projections/Projections.java` : la clause `where p.version < excluded.version`

## Démonstration (5 minutes)

1. Démarrer la V2 et ouvrir Kafka UI (http://localhost:8090) : topics, clés, groupe `enseignement-service`.
2. Swagger : créer un module, montrer le message `ModuleCreated` dans Kafka UI.
3. `docker compose stop professeur-service` : une affectation fonctionne toujours (**201**, contre 503 en V1).
4. Le relancer, passer le professeur `INACTIF` : l'affectation devient `A_REEXAMINER`.
5. `GET /api/enseignements/projections` : éléments et retard.

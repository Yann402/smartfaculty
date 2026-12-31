# Rapport comparatif : OpenFeign (V1) et Kafka (V2)

## Conditions

Même code, mêmes bases, même machine (Linux, 2 cœurs, tout dans Docker), mêmes demandes : créer des affectations par la
passerelle. Chaque version est d'abord chauffée par 300 demandes non retenues. Une seule série par version.
Refaire les mesures sur un autre poste : `python tests/comparaison.py v1`, puis `v2`, puis `rapport`.
Données brutes : [v1.json](mesures/v1.json), [v2.json](mesures/v2.json). Déroulé des pannes : [preuves](preuves).

## Objectifs fixés pour cette machine

| Objectif | V1 | V2 |
|---|---|---|
| p95 nominal sous 500 ms | atteint | atteint |
| p95 en rafale sous 1 500 ms | atteint | atteint |
| Aucun échec sans panne | atteint | atteint |
| Aucune affectation non vérifiée pendant une panne | atteint | sans objet : vérifiée sur la copie locale |

Ces seuils ont été choisis après les premières mesures : ils servent de repère pour détecter une régression, pas de preuve.

## Résultats

| Scénario | Mesure | V1 OpenFeign | V2 Kafka |
|---|---|---|---|
| nominal (500 demandes, 5 simultanées) | Succès | 100 % | 100 % |
| nominal (500 demandes, 5 simultanées) | p50 | 147,4 ms | 106,0 ms |
| nominal (500 demandes, 5 simultanées) | p95 | 262,1 ms | 185,8 ms |
| nominal (500 demandes, 5 simultanées) | Débit | 31,6 /s | 44,8 /s |
| rafale (1000 demandes, 40 simultanées) | Succès | 100 % | 100 % |
| rafale (1000 demandes, 40 simultanées) | p50 | 839,6 ms | 494,6 ms |
| rafale (1000 demandes, 40 simultanées) | p95 | 1279,0 ms | 665,4 ms |
| rafale (1000 demandes, 40 simultanées) | Débit | 44,4 /s | 80,7 /s |
| panne (200 demandes, 5 simultanées) | Succès | 0 % | 100 % |
| panne (200 demandes, 5 simultanées) | p50 | 63,4 ms | 46,9 ms |
| panne (200 demandes, 5 simultanées) | p95 | 118,2 ms | 83,4 ms |
| panne (200 demandes, 5 simultanées) | Débit | 54,8 /s | 98,4 /s |
| module créé puis affecté | p50 | 24,0 ms | 255,5 ms |
| module créé puis affecté | p95 | 45,0 ms | 339,0 ms |
| professeur-service redémarré | premier succès | 29,8 s | 0,0 s |

## Lecture

- **Panne.** C'est la différence principale. En V1, une affectation demande deux appels : sans professeur-service, aucune n'est
  créée. Sur 200 demandes, 5 ont essayé d'appeler le service, puis le circuit s'est ouvert et les 195 autres ont été refusées
  sans appel inutile. En V2, les 200 ont réussi sur la copie locale.
- **Vitesse.** La V2 évite deux appels réseau par affectation, d'où des temps plus courts, surtout en rafale.
- **Fraîcheur.** C'est le prix à payer. Un module créé est utilisable tout de suite en V1, après environ un quart de seconde en
  V2. Une bonne partie de ce délai vient de l'outbox, lue toutes les 300 ms.
- **Rétablissement.** En V1, il faut que le service redémarre, s'enregistre dans Eureka et que le circuit se referme. En V2, il
  n'y a pas eu d'interruption.

## Comparaison qualitative

| Critère | V1 OpenFeign | V2 Kafka |
|---|---|---|
| Couplage dans le temps | fort : les deux services doivent répondre | faible |
| Validation | lecture directe, toujours à jour | copie locale, parfois en retard |
| Erreurs | timeout, circuit breaker, 503 | nouvelles tentatives, DLT, idempotence |
| Rejouer le passé | impossible | oui, depuis les topics |
| Complexité | modérée | plus forte : broker, outbox, inbox, projections, réconciliation |
| Débogage | une trace suffit | deux traces reliées par le `correlationId` |

## Quand choisir quoi

- **OpenFeign** : peu de services, besoin d'une réponse exacte immédiatement, équipe réduite.
- **Kafka** : la disponibilité compte plus que la fraîcheur, plusieurs services s'intéressent aux mêmes changements.

Pour SmartFaculty, la V2 convient mieux aux affectations : un quart de seconde de retard est sans effet pour l'utilisateur,
alors qu'une panne de professeur-service bloquerait tout le travail.

## Limites de ces mesures

- Une seule machine à 2 cœurs, qui fait aussi tourner le générateur de charge : les valeurs absolues ne prédisent pas une
  production. Seul l'écart entre versions, mesuré dans les mêmes conditions, est exploitable.
- Une seule série par version : un petit écart ne prouverait rien.
- La V2 a été mesurée après la V1, donc avec un peu plus de lignes en base.
- Un retard de Kafka, un broker saturé ou un désaccord entre copie et source ne sont pas mesurés ici.

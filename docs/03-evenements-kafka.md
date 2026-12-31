# Version 2 : architecture événementielle

## 1. Principe

```mermaid
flowchart LR
  subgraph F[filiere-service]
    FM[Module] --- FO[Outbox]
  end
  subgraph P[professeur-service]
    PM[Professeur] --- PO[Outbox]
  end
  FO -->|module.events| K((Kafka))
  PO -->|professeur.events| K
  K --> I
  subgraph E[enseignement-service]
    I[Inbox] --> PR[Projections]
    PR --> EM[Affectation] --- EO[Outbox]
  end
  EO -->|enseignement.events| K
  K -.échec définitif.-> D[(DLT)]
```

Le frontend et les contrats REST ne changent pas. Seule l'implémentation de `ReferentielPort` change :
`ReferentielFeign` (V1) ou `ReferentielProjections` (V2), choisie par le profil Spring `kafka`.

## 2. Topics

| Topic | Producteur | Consommateur | Clé | Conservation |
|---|---|---|---|---|
| `module.events` | filiere-service | enseignement-service, module-pedagogique-service | moduleId | compaction |
| `professeur.events` | professeur-service | enseignement-service | professeurId | compaction |
| `enseignement.events` | enseignement-service | module-pedagogique-service | enseignementId | compaction |
| `ai.requests` | module-pedagogique-service | ai-service | demande | 7 jours |
| `ai.results` | ai-service | module-pedagogique-service | demande | 7 jours |
| `pedagogique.events` | module-pedagogique-service | extensions futures | module pédagogique | compaction |
| `*.dlt` (services .NET) | chaque consommateur | analyse manuelle | clé d'origine | 7 jours |
| `*.enseignement.dlt` | enseignement-service | rejeu manuel | clé d'origine | 30 jours |

3 partitions par topic, 1 réplique (un seul broker en développement). Contrat : `contracts/asyncapi.yaml`.

**Pourquoi la compaction ?** Chaque événement porte l'état complet. Kafka conserve au moins le dernier de chaque
agrégat, sans limite de durée : une projection peut toujours être reconstruite.

## 3. Garanties

| Problème | Solution | Code |
|---|---|---|
| Base modifiée mais événement perdu | Outbox dans la même transaction | `Outbox`, `RelaisOutbox` |
| Kafka lent au démarrage | Création des topics réessayée toutes les 10 s | `CreationTopics` |
| Kafka arrêté | L'événement attend dans l'outbox | `RelaisOutbox` |
| Message reçu deux fois | Inbox : `eventId` unique, même transaction que l'effet | `TraitementEvenements.accepter` |
| Messages dans le désordre | Mise à jour seulement si la version est supérieure | `Projections`, clause `where p.version <` |
| Panne passagère | Tentatives espacées pendant 15 s au plus | `ConsommationConfig` |
| Message invalide | Dead Letter Topic immédiat, la suite continue | `ConsommationConfig` |
| Projection pas prête | 503 `PROJECTION_NON_PRETE`, jamais un faux 404 | `Synchronisation.exigerAJour` |
| Professeur désactivé après l'affectation | Statut `A_REEXAMINER` et alerte | `Enseignement.reexaminer` |
| Désactivation pendant une création | Réconciliation toutes les minutes | `Synchronisation.reconcilier` |

## 4. Politique de fraîcheur

- Un élément **présent** dans la projection est utilisé, même si Kafka est arrêté : on privilégie la disponibilité.
- Un élément **absent** n'est déclaré inexistant que si le retard de consommation est nul.
- Reste une courte fenêtre : une donnée créée à l'instant, pas encore envoyée par l'outbox (relais toutes les 300 ms),
  peut recevoir un 404. Il suffit de réessayer.

## 5. Exploitation (administrateur global)

| Route | Effet |
|---|---|
| `GET /api/enseignements/projections` | Éléments, retard, messages en échec |
| `POST /api/enseignements/projections/reconstruction` | Vider et relire les topics depuis le début |
| `POST /api/enseignements/projections/rejeu-echecs` | Retraiter le DLT après correction |
| `POST /api/enseignements/projections/reconciliation` | Contrôler toutes les affectations actives |
| `GET /api/enseignements?statut=A_REEXAMINER` | Affectations à traiter |

Pour lever un `A_REEXAMINER` : modifier l'affectation (`PUT`, elle est revalidée) ou l'annuler.
La reconstruction se lance avec une seule instance d'enseignement-service.

## 6. Résultats observés

Une exécution de `tests/scenario_phase3.py` (2 processeurs, 8 Go). Comparaison complète : [07-comparatif-v1-v2.md](07-comparatif-v1-v2.md).

- création d'un professeur et d'un module, puis affectation possible après environ 400 ms ;
- professeur-service arrêté : 5 affectations sur 5 créées, 29 à 40 ms chacune (en V1 : 503) ;
- Kafka arrêté : module créé, puis événement livré après redémarrage ;
- désactivation d'un professeur : affectation signalée en environ 1 s ;
- reconstruction de 10 éléments : environ 4 s.

## 7. Limites

- Un seul broker : pas de tolérance à la panne de Kafka lui-même. En production, 3 brokers et 3 répliques.
- Kafka est sans authentification, mais joignable seulement sur le réseau Docker.

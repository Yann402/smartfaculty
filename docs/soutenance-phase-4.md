# Fiche de soutenance : phase 4

## À savoir expliquer en une phrase

| Question probable | Réponse |
|---|---|
| Comment Java et .NET communiquent-ils ? | Par HTTP/JSON ou Kafka, avec des contrats partagés (OpenAPI, schémas JSON). Le langage n'a pas d'importance. |
| Comment .NET vérifie-t-il un jeton émis par Spring ? | Avec les clés publiques (JWKS) de security-service : la signature RS256 est un standard. |
| Pourquoi deux « modules » ? | L'un est administratif (code, crédits), l'autre pédagogique (chapitres). Seul `moduleId` les relie. |
| Quel design pattern pour les LLM ? | Stratégie et Adaptateur : une interface `ILLMProvider`, une classe par format de fournisseur. |
| Pourquoi répondre 202 ? | La génération est longue : le client reçoit un identifiant et consulte l'avancement. |
| Pourquoi un modèle simulé ? | Tests gratuits, rapides et reproductibles, et démonstration possible sans Internet. |
| Que faire si le LLM répond n'importe quoi ? | Contrôle par schéma JSON, une seule correction demandée, puis échec visible. |
| Pourquoi ne pas relancer après un délai dépassé ? | Le fournisseur a peut-être déjà traité et facturé la demande. |
| Comment empêcher une publication automatique ? | Insérer, relire et publier sont trois actions humaines ; sans relecture, la publication est refusée. |
| L'étudiant peut-il voir un corrigé ? | Non : il est stocké à part et jamais envoyé. |
| Rôle d'EF Core ? | L'ORM de .NET, équivalent d'Hibernate. Ses migrations jouent le rôle de Flyway. |

## Fichiers à lire avant l'oral, dans cet ordre

1. `ai-service/src/Fournisseurs/ILLMProvider.cs`, puis `OpenAiProvider.cs`
2. `ai-service/src/Generation/Executeur.cs` : méthode `Executer`
3. `module-pedagogique-service/src/Contenus/PublicationService.cs`
4. `module-pedagogique-service/src/Referentiel/IReferentiel.cs`, puis `Http.cs` et `Projections.cs`
5. `ai-service/src/Program.cs` : la résilience des appels aux fournisseurs

## Démonstration (5 minutes, Swagger, services 5 et 6)

1. `prof.alaoui` : créer l'espace du module Machine Learning (`50000000-0000-4000-8000-000000000002`).
2. Demander un `CHAPTER_PLAN` avec `simule`, consulter la demande, puis l'insérer (`application`).
3. Soumettre et publier : refus `REVISION_INCOMPLETE`. Relire les chapitres, publier.
4. `etud.mia` : lire `version-publiee` ; la copie de travail lui est refusée (403).

Tout se rejoue avec `python tests/scenario_phase4.py` (ajouter `--kafka` en version 2).

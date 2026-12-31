# Services pédagogique et IA (.NET 10)

Les TP utilisaient .NET 9, qui n'est plus maintenu depuis novembre 2026. Le projet utilise .NET 10, version LTS.

## 1. Parcours

```mermaid
sequenceDiagram
  participant E as Enseignant
  participant P as module-pedagogique-service
  participant A as ai-service
  participant L as Fournisseur LLM
  participant T as Étudiant
  E->>P: demander un plan
  P->>A: demande (V1 : HTTP, V2 : ai.requests)
  P-->>E: 202 + identifiant
  A->>L: prompt versionné
  L-->>A: texte
  A->>A: extraction du JSON et contrôle du schéma
  A-->>P: résultat (V1 : lu à la consultation, V2 : ai.results)
  P->>P: second contrôle, proposition enregistrée
  E->>P: corriger et insérer dans le brouillon
  E->>P: relire, soumettre, publier
  T->>P: lire la version publiée, sans corrigé
```

## 2. ai-service

| Besoin | Solution | Code |
|---|---|---|
| Plusieurs fournisseurs | Stratégie `ILLMProvider` : OpenAI/OpenRouter, Gemini, Ollama, simulé | `Fournisseurs/` |
| Prompts versionnés | Une version n'est jamais modifiée ; chaque tâche garde la sienne | `Prompts` |
| Sortie structurée | Extraction du JSON, réparation du LaTeX, schéma JSON | `ValidateurSortie`, `Schemas/` |
| Tâches longues | QUEUED, RUNNING, COMPLETED, FAILED en arrière-plan | `Executeur` |
| Pas de double facturation | Identifiant choisi par le demandeur ; aucune relance après un délai dépassé | `GenerationService.Creer`, `Program` |
| Sortie invalide | Une seule demande de correction, puis échec | `Executeur` |
| Limites | Quota de 100 par utilisateur et par 24 h, 2 tâches en parallèle, circuit par fournisseur | configuration |
| Clés API | Variables d'environnement ; la base ne garde que le nom de la variable | `Secrets` |
| Données personnelles | Le prompt ne contient ni nom ni identifiant d'enseignant | `Parametres` |
| Détournement du prompt | Texte de l'enseignant enfermé dans une zone de données | `Prompts.Rediger` |

Modèles prévus : `nemotron` (OpenRouter, gratuit), `gemini`, `openai`, `ollama` et `simule`. Seuls ceux qui sont configurés
dans `.env` apparaissent dans l'application ; `openai` et `ollama`
sont désactivés au départ. L'administrateur global les active et change le nom du modèle avec `PATCH /api/ai/models/{id}`.

## 3. module-pedagogique-service

- **Qui modifie ?** L'enseignant affecté au module, le coordinateur de la filière, l'administrateur de la faculté.
  V1 : question posée à enseignement-service, réponse gardée 30 s. V2 : projection de `enseignement.events`.
- **Statuts** : BROUILLON, EN_REVISION, PUBLIE, ARCHIVE. Modifier un module publié rouvre un brouillon ; les étudiants
  gardent la version précédente jusqu'à la publication suivante.
- **Relecture obligatoire** : tout contenu généré porte la marque « à réviser ». Tant qu'il en reste, publier donne
  `REVISION_INCOMPLETE`.
- **Corrigés** : stockés dans une colonne séparée de la version publiée, jamais envoyés à l'étudiant.
- **Prérequis** : un cycle entre prérequis obligatoires est refusé (`CYCLE_PREREQUIS`).

## 4. Limites

- Le vrai appel à OpenRouter n'a pas été testé pendant le développement (accès réseau fermé) : l'adaptateur est testé sur
  un faux serveur au même format. À valider avec `python tests/scenario_phase4.py --modele nemotron`.
- Les modèles gratuits ont des limites d'usage et changent : le nom du modèle est configurable.
- Le contenu scientifique généré peut être faux : la relecture vérifie qu'un humain a validé, pas que c'est exact.
- Au tout premier démarrage, un message `Failed executing DbCommand` apparaît : EF Core cherche sa table de migrations,
  qui n'existe pas encore. Il est sans conséquence.

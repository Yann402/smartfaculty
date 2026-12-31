# Conception

## 1. Contextes métier

| Contexte | Service | Agrégats | Base |
|---|---|---|---|
| Référentiel académique | filiere-service | Faculté, Département, Filière, Semestre, Module | filiere_db |
| Corps enseignant | professeur-service | Professeur (avec Affiliations), Grade, Spécialité | professeur_db |
| Affectations | enseignement-service | Enseignement | enseignement_db |
| Contenus pédagogiques | module-pedagogique-service | ModulePedagogique | pedagogique_db |
| Génération IA | ai-service | GenerationJob, PromptTemplate, LLMProvider | ai_db |
| Identité | security-service | Compte (rôles et périmètre) | security_db |

« Module » désigne deux choses : le module **administratif** (code, crédits, volumes) appartient à filiere-service,
le module **pédagogique** (chapitres, activités) au service .NET. Seul `moduleId` les relie.

### Qui fait quoi

```mermaid
flowchart LR
  AD([Administrateur]) --> U1(Gérer le référentiel et les professeurs)
  AD --> U2(Gérer les comptes et les modèles d'IA)
  CO([Coordinateur]) --> U3(Affecter un professeur)
  AD --> U3
  EN([Enseignant]) --> U4(Consulter ses enseignements et sa charge)
  EN --> U5(Rédiger un cours, avec ou sans IA)
  EN --> U6(Relire et publier)
  ET([Étudiant]) --> U7(Lire les cours publiés)
```

## 2. Modèle de domaine

```mermaid
classDiagram
  class Faculte { UUID id; String code; String nom; String ville; Statut statut }
  class Departement { UUID id; String code; String nom; Statut statut }
  class Filiere { UUID id; String code; String intitule; String niveau; Statut statut }
  class Semestre { UUID id; int numero; String intitule; Statut statut }
  class ModuleAcademique { UUID id; String code; String intitule; int credits; int volumeCours; int volumeTd; int volumeTp; Statut statut }
  class Professeur { UUID id; String matricule; String nom; String prenom; String emailProfessionnel; UUID userId; StatutProfesseur statut }
  class Affiliation { UUID id; UUID faculteId; UUID departementId; LocalDate dateDebut; LocalDate dateFin }
  class Grade { UUID id; String code; String libelle }
  class Specialite { UUID id; String libelle }
  class Enseignement { UUID id; UUID moduleId; UUID professeurId; String anneeUniversitaire; TypeEnseignement type; String groupe; int volumeHoraire; StatutEnseignement statut }
  Faculte "1" --> "*" Departement
  Departement "1" --> "*" Filiere
  Filiere "1" --> "*" Semestre
  Semestre "1" --> "*" ModuleAcademique
  Professeur "1" *-- "*" Affiliation
  Professeur "*" --> "1" Grade
  Professeur "*" --> "*" Specialite
  Enseignement ..> ModuleAcademique : moduleId
  Enseignement ..> Professeur : professeurId
```

Les flèches pointillées traversent une frontière de service : ce sont des identifiants, pas des clés étrangères.

### Contenus pédagogiques et IA

```mermaid
classDiagram
  class ModulePedagogique { UUID id; UUID moduleId; String titre; String niveau; StatutContenu statut; int versionPubliee }
  class Chapitre { UUID id; String titre; int ordre; bool genereParIa; bool aReviser }
  class Section { UUID id; String titre; String texte; int ordre; bool aReviser }
  class Activite { UUID id; TypeActivite type; String titre; String texte; String corrige; int dureeMinutes; bool aReviser }
  class Objectif { UUID id; String libelle }
  class Prerequis { UUID id; String cible; bool obligatoire }
  class Ressource { UUID id; String type; String titre; String url }
  class VersionModule { int version; StatutContenu statut; Date date; Json contenuPublic }
  class GenerationJob { UUID id; TypeGeneration type; StatutJob statut; int promptVersion }
  class PromptTemplate { TypeGeneration type; int version; String template; String schema }
  class ModeleIa { String id; TypeFournisseur fournisseur; String modele; bool actif }
  ModulePedagogique "1" *-- "*" Chapitre
  ModulePedagogique "1" *-- "*" VersionModule
  Chapitre "1" *-- "*" Section
  Chapitre "1" *-- "*" Activite
  Chapitre "1" *-- "*" Objectif
  Chapitre "1" *-- "*" Prerequis
  Chapitre "1" *-- "*" Ressource
  GenerationJob "*" --> "1" ModeleIa
  GenerationJob "*" --> "1" PromptTemplate
  GenerationJob ..> Chapitre : identifiant
```

Objectifs, prérequis et ressources peuvent aussi être rattachés au module entier.

### Cycle de vie d'un cours

```mermaid
stateDiagram-v2
  [*] --> BROUILLON
  BROUILLON --> EN_REVISION : soumettre
  EN_REVISION --> EN_REVISION : relire un texte de l'IA
  EN_REVISION --> BROUILLON : modifier
  EN_REVISION --> PUBLIE : publier, si tout est relu
  PUBLIE --> BROUILLON : modifier (la version en ligne reste lisible)
  BROUILLON --> ARCHIVE
  EN_REVISION --> ARCHIVE
  PUBLIE --> ARCHIVE
```

## 3. Règles de gestion retenues

| Règle | Où |
|---|---|
| Aucune suppression physique dans le référentiel, archivage uniquement | absence de route DELETE |
| Archivage du bas vers le haut, réactivation du haut vers le bas | `ReglesReferentiel` |
| Unicité : code de faculté ; code par faculté, département ou semestre ; numéro de semestre par filière | contrôle applicatif + contrainte SQL |
| Une affectation exige un professeur actif, un module actif et une affiliation à la faculté du module pendant l'année | `Enseignement.appliquer` |
| Pas de doublon (module, professeur, année, type, groupe), sauf si l'ancienne affectation est annulée | index unique partiel |
| Charge horaire = somme des affectations `ACTIVE`, par type | `EnseignementRepository.totaux` |
| Vérification impossible = 503, jamais de création | `AppelProtege` |

## 4. Création d'une affectation (V1)

```mermaid
sequenceDiagram
  participant C as Client
  participant E as enseignement-service
  participant P as professeur-service
  participant F as filiere-service
  C->>E: POST /api/enseignements
  E->>P: GET /api/professeurs/{id}
  alt inexistant
    P-->>E: 404
    E-->>C: 404
  else panne ou délai dépassé
    E-->>C: 503, rien n'est créé
  else trouvé
    P-->>E: 200
    E->>F: GET /api/modules/{id}
    F-->>E: 200
    E->>E: règles métier puis transaction locale
    E-->>C: 201 ou 409
  end
```

## 5. Une seule interface pour les deux versions

Le métier dépend de l'interface `ReferentielPort`, pas de Feign (architecture hexagonale) :

```mermaid
flowchart LR
  S[EnseignementService] --> P{{ReferentielPort}}
  F[ReferentielFeign - V1] -.implémente.-> P
  K[ReferentielProjections - V2] -.implémente.-> P
```

## 6. Limites connues

- En V1, le professeur peut être désactivé entre la vérification distante et l'enregistrement. La V2 traite ce cas avec
  le statut `A_REEXAMINER`.
- Les `faculteId` et `departementId` d'une affiliation ne sont pas vérifiés auprès de filiere-service.
- Le total des heures affectées n'est pas comparé au volume prévu du module (non demandé par le cahier des charges).

## 7. Conventions

UUID partout, dates UTC ISO 8601, pagination `contenu/page/taille/totalElements/totalPages`, erreurs Problem Details
avec `code` et `correlationId`, en-tête `X-Correlation-Id` propagé entre services.
Versions : Java 17, Spring Boot 4.1.2, Spring Cloud 2025.1.4, PostgreSQL 17.

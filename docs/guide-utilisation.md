# Guide d'utilisation et de test

Environ 40 minutes, dont une dizaine à attendre les réponses de l'IA. Chaque étape indique ce qu'il faut faire et ce qui doit apparaître.

## Les deux versions

C'est la même application, avec les mêmes écrans et les mêmes données. Seule change la façon dont les services se parlent.
Exemple : affecter Sara Alaoui au module « Vision par ordinateur ».

- **Version 1 (OpenFeign), comme un appel téléphonique.** Au moment de l'affectation, enseignement-service appelle
  professeur-service (« Sara est-elle active ? »), puis filiere-service (« le module est-il ouvert ? »). Si l'un ne répond
  pas, il ne peut pas vérifier : il refuse.
- **Version 2 (Kafka), comme un carnet d'adresses tenu à jour.** Chaque service annonce ses changements.
  enseignement-service les note dans sa base. Au moment de l'affectation, il lit son carnet et n'appelle personne.

| | Version 1 | Version 2 |
|---|---|---|
| Démarrer | `docker compose up -d --remove-orphans` | `docker compose -f compose.yaml -f compose.kafka.yaml up -d` |
| Si professeur-service tombe | refus, rien n'est enregistré | l'affectation réussit |
| Défaut | dépend des autres services | la copie a un court retard |

Une seule version tourne à la fois. On passe de l'une à l'autre sans perdre les données.

## Préparation

1. Si les tests du terminal ont déjà tourné, effacer leurs modules d'essai :
   `docker compose -f compose.yaml -f compose.kafka.yaml down -v`. **Toutes** les données sont effacées, y compris les cours
   créés à la main.
2. Démarrer la version 2 (tableau ci-dessus), attendre deux à trois minutes.
3. `docker compose -f compose.yaml -f compose.kafka.yaml ps` : les services sont « healthy ». `bases` n'y figure pas : il
   crée les bases, puis s'arrête.
4. Ouvrir http://localhost:3000.

| Compte | Rôle | Mot de passe |
|---|---|---|
| `admin` | Administrateur global | `ADMIN_PASSWORD` du fichier `.env` |
| `prof.alaoui` | Enseignante | `DEMO_PASSWORD` |
| `etud.mia` | Étudiant | `DEMO_PASSWORD` |

La date de la page d'accueil est celle du jour : elle change toute seule.

## A. Administrateur : créer un module

| À faire | Résultat attendu |
|---|---|
| Se connecter avec `admin` | Tableau de bord |
| **Référentiel**, puis Faculté des Sciences et Techniques, Informatique, Master Intelligence Artificielle, Semestre 3 | La liste des modules |
| **Ajouter un module**, puis **Ajouter** sans rien remplir | Un message rouge sous chacun des six champs |
| Remplir : code `VO-S3`, intitulé `Vision par ordinateur`, 5 crédits, 20 h de cours, 10 h de TD, 10 h de TP. **Ajouter** | Le module apparaît dans la liste |
| Recommencer avec le même code | Refus : ce code existe déjà |

## B. Administrateur : affecter l'enseignante

| À faire | Résultat attendu |
|---|---|
| **Affectations**, **Affecter un professeur** | Une fenêtre s'ouvre |
| Module : taper `Vision`. Professeur : taper `Alaoui`. Type Cours, 20 heures. **Affecter** | Ligne « Active » dans le tableau |
| Refaire exactement la même affectation | Refus : ce professeur a déjà cette affectation |
| **Professeurs**, Sara Alaoui | Sa charge horaire a augmenté de 20 h |
| **Se déconnecter** | Retour à l'accueil |

## C. Enseignante : préparer le cours avec l'IA

| À faire | Résultat attendu |
|---|---|
| Se connecter avec `prof.alaoui` | Mes enseignements, sans menu d'administration |
| Ligne « Vision par ordinateur » : **Préparer le cours** | L'espace du cours, statut Brouillon |
| **Studio IA**, contenu **Plan du cours**, modèle **NVIDIA Nemotron**, consigne `Quatre chapitres.`, **Demander à l'IA** | « L'IA rédige », puis une proposition au bout d'une minute environ |
| Lire, puis **Insérer dans le brouillon** | Les chapitres proposés dans le sommaire, avec un point rouge |
| Retourner au **Studio IA**, choisir le premier chapitre, demander un **Cours rédigé**, puis un **TD avec corrigé** et un **Quiz**, et les insérer | Textes à trait pointillé : « Écrit par l'IA, à relire » |
| Cliquer sur le crayon d'une section et changer une phrase | L'aperçu suit la saisie |

On peut quitter la page pendant la rédaction : la réponse attend dans l'historique du Studio IA.

| Si | Alors |
|---|---|
| Nemotron n'est pas proposé | `OPENROUTER_API_KEY` manque dans `.env`. L'ajouter, puis relancer `up -d` |
| « Limite du fournisseur atteinte » | Le quota gratuit est épuisé : attendre, ou choisir le modèle simulé |
| Pas d'Internet | Choisir **Simulé (hors ligne)** : même parcours, en quelques secondes. Ses textes commencent par « [Simulé] » |

## D. Enseignante : relire et publier

| À faire | Résultat attendu |
|---|---|
| **Passer en révision** | Statut « En révision », bouton **Publier** grisé |
| Ouvrir chaque chapitre et cliquer partout sur **J'ai relu** | Les points rouges disparaissent |
| **Publier**, puis confirmer | Statut « Publié » |
| Onglet **Versions** | Version 1, en ligne |

## E. Étudiant : lire le cours

| À faire | Résultat attendu |
|---|---|
| Se connecter avec `etud.mia` | Un seul menu : Cours publiés |
| Ouvrir le cours, puis **Commencer** | Le cours mis en page, puis les activités. Aucun corrigé |
| Aller à http://localhost:3000/comptes | « Page introuvable » : ce rôle n'y a pas accès |

## F. La panne en version 2

1. Avec `admin`, ouvrir **Affectations**, **Affecter un professeur**. Choisir Vision par ordinateur, Sara Alaoui, type **TD**,
   10 heures. **Ne pas valider.**
2. Dans le terminal : `docker compose -f compose.yaml -f compose.kafka.yaml stop professeur-service`
3. Cliquer sur **Affecter**. Résultat : l'affectation **réussit**, alors que le service est arrêté.
4. Remettre le service : `docker compose -f compose.yaml -f compose.kafka.yaml start professeur-service`

La fenêtre est ouverte avant la panne parce que la liste des professeurs vient justement de ce service.

## G. La même panne en version 1

1. `docker compose up -d --remove-orphans`, attendre deux à trois minutes, puis recharger la page.
2. Refaire l'étape F1 avec le type **TP**.
3. `docker compose stop professeur-service`
4. Cliquer sur **Affecter** : « Vérification impossible, professeur-service est indisponible. Aucune affectation n'a été
   enregistrée. »
5. Cliquer encore six fois, puis ouvrir **Supervision** : le circuit de professeur-service n'est plus « Fermé ». Il est
   « Ouvert » pendant dix secondes, puis « À l'essai ».
6. `docker compose start professeur-service`, attendre une minute, réessayer : l'affectation réussit.

## Masquer le modèle simulé

Mettre `IA_SIMULATION=` (vide) dans `.env`, puis relancer `up -d`. Les tests automatisés, eux, en ont besoin.

## Ce que vérifient les tests du terminal

Ils rejouent ces parcours en appelant l'API, sans l'interface. Ils ne sont pas nécessaires pour utiliser l'application.
`scenario_phase4.py` emploie le modèle simulé ; ajouter `--modele nemotron` pour le vrai modèle, `--kafka` en version 2 pour
tester aussi l'arrêt d'ai-service (modèle simulé seulement).

| Ligne de `scenario_phase4.py` | Ce qu'elle prouve |
|---|---|
| espace refusé sans affectation, 403 | Un enseignant ne touche pas au cours d'un autre |
| affectation, 201 | L'administrateur l'a créée |
| espace pédagogique créé, 201 | L'affectation a ouvert le droit, dans un autre service et un autre langage |
| un autre administrateur de faculté est refusé, 403 | Le périmètre est respecté |
| plan généré, TERMINEE | L'IA a répondu au bon format |
| rien n'est inséré sans l'enseignante, 0 | L'IA ne modifie jamais un cours seule |
| chapitres insérés, à réviser | Ils portent la marque « à relire » |
| COURSE, TD, QUIZ généré puis inséré | Chaque type de contenu fonctionne |
| publication refusée sans relecture | La relecture est obligatoire |
| étudiant : brouillon invisible, 404 | Il ne sait même pas que le brouillon existe |
| publication après relecture, 200 | Le parcours normal aboutit |
| version publiée lisible, 200 | L'étudiant lit le cours |
| aucun corrigé transmis, None | Le corrigé n'est pas envoyé |
| copie de travail interdite, 403 | L'étudiant ne lit que la version publiée |
| V2 : la demande est acceptée et attendra, 202 | ai-service arrêté, Kafka garde la demande |
| V2 : elle est traitée au redémarrage | Rien n'est perdu |

200 et 201 : réussi. 202 : accepté, traité plus tard. 403 : interdit. 404 : introuvable. 503 : momentanément indisponible.

| Autre fichier | Version | Rôle |
|---|---|---|
| `scenario_phase2.py` | 1 | Connexion, droits, panne et circuit, deux instances |
| `scenario_phase3.py` | 2 | Copies locales, Kafka arrêté, doublons, reconstruction |
| `comparaison.py` | 1 puis 2 | Mesures du rapport comparatif |
| `diagnostic.py` | les deux | État du projet et de la clé OpenRouter |

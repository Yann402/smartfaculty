# SmartFaculty

Plateforme de gestion universitaire et pédagogique en microservices (Spring Boot, ASP.NET Core, React).

Interface : **http://localhost:3000**

## Démarrer

Prérequis : Docker Desktop lancé. Tout le reste (Java, .NET, PostgreSQL...) est dans les conteneurs.

```powershell
copy .env.example .env      # la première fois, puis remplacer les valeurs
docker compose up -d --build
docker compose ps           # 11 conteneurs "healthy"
```

### Choisir la version

| Version | Commande |
|---|---|
| 1 : OpenFeign | `docker compose up -d --remove-orphans` |
| 2 : Kafka | `docker compose -f compose.yaml -f compose.kafka.yaml up -d` |
| Avec Prometheus, Grafana et Jaeger | ajouter `-f compose.observabilite.yaml` avant `up` |

On passe de l'une à l'autre avec ces mêmes commandes, sans perdre les données : au démarrage en version 2, chaque
service publie ce que Kafka ne connaît pas encore.

| Adresse | Rôle |
|---|---|
| http://localhost:3000 | Application |
| http://localhost:8080/swagger-ui.html | Toutes les API, par la passerelle |
| http://localhost:8761 | Tableau de bord Eureka |
| http://localhost:9000/login | Page de connexion |
| `localhost:5450` | PostgreSQL |
| http://localhost:8090 | Kafka UI (version 2 ; compte `admin`, mot de passe `ADMIN_PASSWORD`) |

Dans Swagger : bouton **Authorize**, cocher `openid`, puis **Authorize** et se connecter.

| Compte | Rôle | Périmètre |
|---|---|---|
| `admin` | Administrateur global | tout |
| `admin.fst`, `admin.feg` | Administrateur de faculté | Sciences, Économie |
| `coord.mia` | Coordinateur | filière Master IA |
| `prof.alaoui` | Enseignant | ses affectations |
| `etud.mia` | Étudiant | filière Master IA |

Mots de passe : `ADMIN_PASSWORD` pour `admin`, `DEMO_PASSWORD` pour les autres. Ils ne sont lus qu'à la création des comptes.

## Services

| Service | Port interne | Exposé sur le poste |
|---|---|---|
| frontend (React, nginx) | 3000 | oui |
| discovery-service (Eureka) | 8761 | oui |
| config-service | 8888 | non |
| security-service (OIDC) | 9000 | oui |
| gateway-service | 8080 | oui |
| filiere / professeur / enseignement-service | 8081 / 8082 / 8083 | non |
| module-pedagogique-service (.NET) | 8091 | non |
| ai-service (.NET) | 8092 | non |

La configuration commune est dans `config-repository/`. config-service prend une modification en compte en quelques
secondes ; il reste à redémarrer les services concernés.
Pour utiliser un dépôt distant : `CONFIG_GIT_URI` dans `.env`.

## Intelligence artificielle

L'application n'affiche que les modèles configurés dans `.env`. Sans clé, seul le modèle **simulé** apparaît. Pour un vrai modèle gratuit, créer une
clé sur https://openrouter.ai/keys, l'écrire dans `.env` (`OPENROUTER_API_KEY=...`), puis relancer la commande de démarrage.
La clé reste dans le conteneur `ai-service` : ni Git ni le navigateur ne la voient.

## Tester

```powershell
cd services-java
mvn verify                                          # tests automatisés (JDK 17+, Maven, Docker lancé)
cd ../services-dotnet/ai-service/tests ; dotnet test   # SDK .NET 10, Docker lancé
cd ../../module-pedagogique-service/tests ; dotnet test
cd ../../..
python tests/scenario_phase2.py --instances         # version 1 démarrée : droits, circuit breaker, deux instances
python tests/scenario_phase3.py                     # version 2 démarrée : projections, pannes, reconstruction
python tests/scenario_phase4.py                     # version 1 ; ajouter --kafka en version 2, --modele nemotron pour un vrai modèle
cd frontend ; npm ci ; npm test                     # Node 22
npx playwright install chromium ; npm run e2e       # parcours complets, version 1 ou 2 démarrée
```

## En cas de problème

`python tests/diagnostic.py` affiche l'état des conteneurs, la version active, les événements en attente et les erreurs
récentes. Il ne modifie rien et masque les valeurs du fichier `.env`.

## Documentation

- [Conception : domaines, modèles, contrats](docs/01-conception.md)
- [Infrastructure, sécurité et résilience](docs/02-infrastructure-securite.md)
- [Architecture événementielle (Kafka)](docs/03-evenements-kafka.md)
- [Services pédagogique et IA (.NET)](docs/04-pedagogie-ia.md)
- [Frontend](docs/05-frontend.md)
- [Supervision et exploitation](docs/06-supervision-exploitation.md)
- [Rapport comparatif V1/V2](docs/07-comparatif-v1-v2.md)
- [Guide d'utilisation et de test](docs/guide-utilisation.md)
- [Preuves des scénarios de panne](docs/preuves)
- [Recette](docs/recette.md) et [déroulé de la démonstration](docs/demonstration.md)
- Contrats : [AsyncAPI](contracts/asyncapi.yaml), [schémas des événements](contracts/evenements), [OpenAPI](contracts/openapi)
- Fiches de soutenance : [phase 1](docs/soutenance-phase-1.md), [phase 2](docs/soutenance-phase-2.md), [phase 3](docs/soutenance-phase-3.md), [phase 4](docs/soutenance-phase-4.md), [phase 5](docs/soutenance-phase-5.md)

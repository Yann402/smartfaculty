# Démonstration finale (environ 12 minutes)

Avant : démarrer la version 2 avec la supervision, ouvrir http://localhost:3000, Grafana et Jaeger.

| Étape | À faire | À dire |
|---|---|---|
| 1. Administration | `admin` : Référentiel, ajouter un module en Semestre 3 | La passerelle vérifie le jeton, filiere-service vérifie le périmètre |
| 2. Affectation | Affecter Sara Alaoui, puis refaire la même : refus | enseignement-service lit sa copie locale, sans appeler les autres |
| 3. IA | `prof.alaoui` : Préparer le cours, Studio IA, plan, insérer | Rien n'entre dans le cours sans un clic ; le pointillé marque ce qui reste à relire |
| 4. Révision | Passer en révision : « Publier » est bloqué ; relire, publier | La règle est dans le service, pas seulement dans l'écran |
| 5. Étudiant | `etud.mia` : lire le cours | Le corrigé n'est même pas envoyé au navigateur |
| 6. Trace | Jaeger, tag `correlationId` | Une création de module traverse Java, Kafka et .NET |
| 7. Panne en V2 | arrêter professeur-service, créer une affectation | Elle réussit |
| 8. Panne en V1 | `docker compose up -d --remove-orphans`, même panne | 503, puis circuit ouvert dans Supervision |
| 9. Conclusion | [Comparatif](07-comparatif-v1-v2.md) | Disponibilité contre fraîcheur |

Si Internet ou OpenRouter est lent, garder le modèle « Simulé » : le parcours est identique.

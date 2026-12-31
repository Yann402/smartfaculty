"""Scénario réel de la phase 3 (version 2, Kafka), sur la pile démarrée avec compose.kafka.yaml.

Usage : python tests/scenario_phase3.py            depuis la racine du projet
Il arrête puis relance professeur-service et kafka. Les données créées restent en base.
"""
import secrets

import outils
from outils import *

outils.FICHIERS += ["-f", "compose.kafka.yaml"]
unique = secrets.token_hex(3)
admin = jeton("admin", ENV["ADMIN_PASSWORD"])
S3 = "40000000-0000-4000-8000-000000000001"


def projections():
    s, corps, _ = appeler("GET", "/api/enseignements/projections", admin)
    return corps if s == 200 else []


def creer_module(code):
    s, m, _ = appeler("POST", "/api/modules", admin, dict(semestreId=S3, code=code, intitule="Module " + code, credits=3,
                      volumeCours=20, volumeTD=10, volumeTP=10))
    return s, m.get("id")


def creer_professeur(nom):
    _, grades, _ = appeler("GET", "/api/grades", admin)
    _, p, _ = appeler("POST", "/api/professeurs", admin, dict(
        matricule=nom, nom=nom, prenom="Test", emailProfessionnel=nom.lower() + "@smartfaculty.local", gradeId=grades[0]["id"],
        affiliations=[dict(faculteId=FST, dateDebut="2024-09-01")]))
    return p["id"]


def affecter(module, professeur, groupe):
    return appeler("POST", "/api/enseignements", admin, affectation(module, professeur, "TD", groupe))


print("--- Initialisation des projections (données créées avant Kafka)")
verifier("projections prêtes, sans retard",
         attendre(lambda: len(projections()) == 2 and all(p["elements"] > 0 and p["retard"] == 0 for p in projections()), 90)
         is not None, True)
for p in projections():
    print("    ", p)

print("--- Propagation d'une création")
_, module = creer_module("K" + unique)
prof = creer_professeur("K" + unique)
debut = time.time()
statut = 0
while statut != 201 and time.time() - debut < 20:
    statut, enseignement, _ = affecter(module, prof, "A")
print("     délai avant affectation possible :", round((time.time() - debut) * 1000), "ms")
verifier("affectation validée sur les projections", statut, 201)
verifier("doublon refusé comme en V1", affecter(module, prof, "A")[1].get("code"), "DOUBLON")

print("--- professeur-service arrêté : la V2 continue")
compose("stop", "professeur-service")
durees = []
for i in range(5):
    t = time.time()
    s, _, _ = affecter(module, prof, f"B{i}")
    durees.append(round((time.time() - t) * 1000))
    if s != 201:
        break
verifier("5 affectations créées pendant la panne", (s, len(durees)), (201, 5))
print("     durées (ms) :", durees)
compose("up", "-d", "--wait", "professeur-service")

print("--- Kafka arrêté : rien n'est perdu")
compose("stop", "kafka")
s, tardif = creer_module("T" + unique)
verifier("module créé alors que Kafka est arrêté", s, 201)
s, corps, _ = affecter(tardif, prof, "C")
verifier("module encore inconnu ici : 503, pas un faux 404", (s, corps.get("code")), (503, "PROJECTION_NON_PRETE"))
verifier("un module déjà projeté reste utilisable", affecter(module, prof, "D")[0], 201)
compose("up", "-d", "--wait", "kafka")
delai = attendre(lambda: affecter(tardif, prof, "C")[0] == 201, 90, 0.5)
print("     rattrapage après redémarrage :", delai, "ms")
verifier("l'événement en attente a été livré", delai is not None, True)

print("--- Désactivation tardive")
attendre(lambda: appeler("PATCH", f"/api/professeurs/{prof}/statut", admin, dict(statut="INACTIF"))[0] == 200, 60, 1)
lire = lambda: appeler("GET", "/api/enseignements/" + enseignement["id"], admin)[1]
delai = attendre(lambda: lire()["statut"] == "A_REEXAMINER", 60)
print("     détectée en", delai, "ms :", lire()["statut"], lire()["motifReexamen"])
verifier("affectation signalée à l'administrateur", lire()["motifReexamen"], "PROFESSEUR_INACTIF")

print("--- Reconstruction complète des projections")
avant = [p["elements"] for p in projections()]
verifier("reconstruction acceptée", appeler("POST", "/api/enseignements/projections/reconstruction", admin)[0], 202)
delai = attendre(lambda: [p["elements"] for p in projections()] == avant and all(p["retard"] == 0 for p in projections()), 60, 0.3)
print("     terminée en", delai, "ms, éléments :", avant)
verifier("projections identiques après reconstruction", delai is not None, True)
verifier("aucun message en échec", [p["enEchec"] for p in projections()], [0, 0])

bilan()

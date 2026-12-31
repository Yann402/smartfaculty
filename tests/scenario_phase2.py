"""Scénario réel de la phase 2 (version 1, OpenFeign), sur la pile Docker démarrée (bibliothèque standard uniquement).

Usage : python tests/scenario_phase2.py            depuis la racine du projet
Il lit les mots de passe dans .env, arrête puis relance professeur-service, et ne supprime rien.
"""
import secrets, sys, time

from outils import *

unique = secrets.token_hex(3)
admin = jeton("admin", ENV["ADMIN_PASSWORD"])
demo = {u: jeton(u, ENV["DEMO_PASSWORD"]) for u in ("admin.fst", "admin.feg", "coord.mia", "prof.alaoui", "etud.mia")}

print("--- Authentification")
verifier("sans jeton", appeler("GET", "/api/facultes")[0], 401)
verifier("jeton falsifié", appeler("GET", "/api/facultes", admin[:-6] + "AAAAAA")[0], 401)
verifier("administrateur", appeler("GET", "/api/facultes", admin)[0], 200)

print("--- Périmètres")
verifier("admin.fst crée un département dans FST", appeler("POST", "/api/departements", demo["admin.fst"],
         dict(faculteId=FST, code="D" + unique, nom="Test"))[0], 201)
verifier("admin.feg ne peut pas dans FST", appeler("POST", "/api/departements", demo["admin.feg"],
         dict(faculteId=FST, code="E" + unique, nom="Test"))[0], 403)
verifier("coord.mia affecte dans sa filière", appeler("POST", "/api/enseignements", demo["coord.mia"],
         affectation(DL, ALAOUI, "TD", "G" + unique))[0], 201)
verifier("coord.mia ne peut pas en Finance", appeler("POST", "/api/enseignements", demo["coord.mia"],
         affectation(FINANCE, BENNANI, "TD", "G" + unique))[0], 403)
_, mes, _ = appeler("GET", "/api/enseignements?taille=50", demo["prof.alaoui"])
verifier("prof.alaoui ne voit que ses affectations", {e["professeurId"] for e in mes["contenu"]}, {ALAOUI})
verifier("prof.alaoui ne lit pas la fiche de Bennani", appeler("GET", "/api/professeurs/" + BENNANI, demo["prof.alaoui"])[0], 403)
verifier("etud.mia n'accède pas aux affectations", appeler("GET", "/api/enseignements", demo["etud.mia"])[0], 403)
verifier("supervision refusée à un admin de faculté", appeler("GET", "/supervision/circuits", demo["admin.fst"])[0], 403)

print("--- Panne de professeur-service et Circuit Breaker")


def etat():
    return appeler("GET", "/supervision/circuits", admin)[1]["circuitBreakers"]["professeur-service"]["state"]


compose("stop", "professeur-service")
codes, durees = [], []
for i in range(12):
    t = time.time()
    s, corps, _ = appeler("POST", "/api/enseignements", admin, affectation(DL, ALAOUI, "TP", "P" + unique))
    durees.append(round((time.time() - t) * 1000))
    codes.append(corps.get("code"))
print("     codes :", codes)
print("     durées (ms) :", durees)
verifier("le circuit s'est ouvert", "CIRCUIT_OUVERT" in codes, True)
verifier("aucune affectation créée pendant la panne",
         sum(e["groupe"] == "P" + unique for e in appeler("GET", "/api/enseignements?type=TP&size=100", admin)[1]["contenu"]), 0)
verifier("passerelle : service absent", appeler("GET", "/api/professeurs", admin)[0], 503)
compose("up", "-d", "--wait", "professeur-service")
debut, statut = time.time(), 0
while statut != 201 and time.time() - debut < 60:
    time.sleep(2)
    statut, _, _ = appeler("POST", "/api/enseignements", admin, affectation(DL, ALAOUI, "TP", "P" + unique))
verifier("création possible après reprise", statut, 201)
for i in range(3):
    appeler("POST", "/api/enseignements", admin, affectation(DL, ALAOUI, "TP", "Q" + unique + str(i)))
verifier("le circuit s'est refermé", etat(), "CLOSED")

if "--instances" in sys.argv:
    print("--- Deux instances de filiere-service")
    compose("up", "-d", "--wait", "--scale", "filiere-service=2", "filiere-service")
    time.sleep(20)
    vues = [appeler("GET", "/api/facultes", admin)[2]["X-Instance"] for _ in range(10)]
    print("     répartition :", {v: vues.count(v) for v in set(vues)})
    verifier("deux instances répondent", len(set(vues)), 2)
    compose("up", "-d", "--wait", "--scale", "filiere-service=1", "filiere-service")
    time.sleep(20)
    verifier("le service répond avec une seule instance",
             {appeler("GET", "/api/facultes", admin)[0] for _ in range(6)}, {200})

bilan()

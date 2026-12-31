"""Scénario fil rouge de la phase 4 : de la demande à l'IA jusqu'à la lecture par l'étudiant.

Usage, depuis la racine du projet :
  python tests/scenario_phase4.py                     version 1 démarrée
  python tests/scenario_phase4.py --kafka             version 2 démarrée
  python tests/scenario_phase4.py --modele nemotron   avec un vrai modèle (clé dans .env)
"""
import secrets

import outils
from outils import *

if "--kafka" in sys.argv:
    outils.FICHIERS += ["-f", "compose.kafka.yaml"]
modele = sys.argv[sys.argv.index("--modele") + 1] if "--modele" in sys.argv else "simule"
unique = secrets.token_hex(3)
admin = jeton("admin", ENV["ADMIN_PASSWORD"])
prof, etudiant, feg = (jeton(u, ENV["DEMO_PASSWORD"]) for u in ("prof.alaoui", "etud.mia", "admin.feg"))
S3 = "40000000-0000-4000-8000-000000000001"
P = "/api/modules-pedagogiques"

print("--- L'administrateur crée le module, puis y affecte l'enseignante")
_, m, _ = appeler("POST", "/api/modules", admin, dict(semestreId=S3, code="IA" + unique, intitule="Réseaux de neurones " + unique,
                  credits=6, volumeCours=24, volumeTD=12, volumeTP=12))
dernier = {}


def essayer(attendu, *appel):
    """Réessaie : en V2, les données mettent un instant à arriver. Garde la dernière réponse pour l'afficher en cas d'échec."""
    def tentative():
        s, corps, _ = appeler(*appel)
        dernier.update(statut=s, corps=corps)
        return s == attendu
    if attendre(tentative, 45, 0.5) is None:
        print("     dernière réponse :", dernier["statut"], dernier["corps"].get("code"), dernier["corps"].get("detail"))
        print("     Arrêt du scénario. Lancez : python tests/diagnostic.py")
        verifier("étape attendue", dernier["statut"], attendu)
        bilan()
    return dernier["corps"]


essayer(403, "POST", P, prof, dict(moduleId=m["id"]))
verifier("espace refusé sans affectation", dernier["statut"], 403)
essayer(201, "POST", "/api/enseignements", admin, affectation(m["id"], ALAOUI, "COURS", None))
verifier("affectation", dernier["statut"], 201)
if "--kafka" not in sys.argv:
    time.sleep(31)  # V1 : le refus précédent reste en cache 30 s

print("--- L'enseignante ouvre son espace et demande un plan")
espace = essayer(201, "POST", P, prof, dict(moduleId=m["id"], niveau="Master 2"))
verifier("espace pédagogique créé", dernier["statut"], 201)
url = f"{P}/{espace['id']}"
verifier("un autre administrateur de faculté est refusé", appeler("GET", url, feg)[0], 403)


def generer(**demande):
    s, d, _ = appeler("POST", url + "/generations", prof, dict(modelId=modele, **demande))
    if s != 202:
        print("     refus :", s, d)
        return None
    t = time.time()
    while d["statut"] == "EN_ATTENTE" and time.time() - t < 400:
        time.sleep(0.5)
        _, d, _ = appeler("GET", f"{url}/generations/{d['id']}", prof)
    print(f"     {demande['type']} : {d['statut']} en {time.time() - t:.1f} s", d.get("erreurCode") or "", d.get("erreurMessage") or "")
    return d


plan = generer(type="CHAPTER_PLAN", volumeHoraire=24, instructions="Quatre chapitres.")
verifier("plan généré", plan and plan["statut"], "TERMINEE")
if not plan or plan["statut"] != "TERMINEE":
    print("     Le modèle n'a rien produit, la suite n'a pas de sens. Pour la clé : python tests/diagnostic.py")
    bilan()
verifier("rien n'est inséré sans l'enseignante", len(appeler("GET", url, prof)[1]["chapitres"]), 0)
_, detail, _ = appeler("POST", f"{url}/generations/{plan['id']}/application", prof, {"contenu": plan["proposition"]})
verifier("chapitres insérés, à réviser", detail["elementsAReviser"] > 0, True)
chapitre = detail["chapitres"][0]["id"]
for t in ("COURSE", "TD", "QUIZ"):
    d = generer(type=t, chapitreId=chapitre)
    verifier(t + " généré puis inséré", d and appeler("POST", f"{url}/generations/{d['id']}/application", prof, {"contenu": None})[0], 200)

print("--- Révision humaine puis publication")
appeler("POST", url + "/soumission", prof)
verifier("publication refusée sans relecture", appeler("POST", url + "/publication", prof)[1].get("code"), "REVISION_INCOMPLETE")
verifier("étudiant : brouillon invisible", appeler("GET", url + "/version-publiee", etudiant)[0], 404)
_, detail, _ = appeler("GET", url, prof)
for c in detail["chapitres"]:
    for genre, elements in (("chapitres", [c]), ("sections", c["sections"]), ("activites", c["activites"])):
        for e in elements:
            if e["aReviser"]:
                appeler("PATCH", f"/api/{genre}/{e['id']}/revision", prof)
verifier("publication après relecture", appeler("POST", url + "/publication", prof)[0], 200)

print("--- L'étudiant consulte")
s, v, _ = appeler("GET", url + "/version-publiee", etudiant)
verifier("version publiée lisible", s, 200)
activites = v["contenu"]["chapitres"][0]["activites"]
verifier("aucun corrigé transmis", [a["corrige"] for a in activites], [None] * len(activites))
verifier("copie de travail interdite", appeler("GET", url, etudiant)[0], 403)
verifier("module présent dans sa liste", espace["id"] in [x["id"] for x in appeler("GET", P, etudiant)[1]], True)

if modele == "simule":
    print("--- ai-service arrêté")
    compose("stop", "ai-service")
    s, d, _ = appeler("POST", url + "/generations", prof, dict(type="SUMMARY", chapitreId=chapitre, modelId=modele))
    if "--kafka" in sys.argv:
        verifier("V2 : la demande est acceptée et attendra", s, 202)
        compose("up", "-d", "--wait", "ai-service")
        fini = attendre(lambda: appeler("GET", f"{url}/generations/{d['id']}", prof)[1]["statut"] == "TERMINEE", 60, 0.5)
        verifier("V2 : elle est traitée au redémarrage", fini is not None, True)
    else:
        verifier("V1 : erreur 503 explicite", s, 503)
        compose("up", "-d", "--wait", "ai-service")

bilan()

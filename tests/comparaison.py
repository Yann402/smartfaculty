"""Mesure la même charge sur la version démarrée, puis compare V1 (OpenFeign) et V2 (Kafka).

  python tests/comparaison.py v1        après : docker compose up -d
  python tests/comparaison.py v2        après : docker compose -f compose.yaml -f compose.kafka.yaml up -d
  python tests/comparaison.py rapport   affiche le tableau comparatif

Avant les mesures, mettre LIMITE_REQUETES=100000 dans .env : on mesure les services, pas la limite de la passerelle.
Les mesures créent environ 2 000 affectations d'essai. Pour retrouver ensuite les données de démonstration :
docker compose -f compose.yaml -f compose.kafka.yaml down -v (efface toutes les bases).
"""
import concurrent.futures, itertools, os, platform, statistics
from outils import *

MESURES = RACINE / "docs" / "mesures"
SEMESTRE = "40000000-0000-4000-8000-000000000001"
SCENARIOS = {"nominal": (500, 5), "rafale": (1000, 40), "panne": (200, 5)}  # nombre de demandes, demandes simultanées
essai = secrets.token_hex(3)


def creer(admin, module, groupe):
    debut = time.perf_counter()
    try:
        statut, corps, _ = appeler("POST", "/api/enseignements", admin, affectation(module, ALAOUI, "TD", groupe))
    except OSError as e:  # délai dépassé ou connexion coupée
        statut, corps = 0, {"code": type(e).__name__}
    return statut, corps.get("code"), (time.perf_counter() - debut) * 1000


def centile(valeurs, p):
    return round(statistics.quantiles(valeurs, n=100, method="inclusive")[p - 1], 1)


def charge(admin, nom, nombre, simultanees):
    debut = time.perf_counter()
    with concurrent.futures.ThreadPoolExecutor(simultanees) as pool:
        resultats = list(pool.map(lambda i: creer(admin, DL, f"{nom[:3]}-{essai}-{i}"), range(nombre)))
    duree = time.perf_counter() - debut
    temps = [t for _, _, t in resultats]
    codes = {}
    for statut, code, _ in resultats:
        if statut != 201:
            codes[f"{statut} {code}"] = codes.get(f"{statut} {code}", 0) + 1
    r = dict(demandes=nombre, simultanees=simultanees, succes=round(100 * sum(s == 201 for s, _, _ in resultats) / nombre, 1),
             p50=centile(temps, 50), p95=centile(temps, 95), debit=round(nombre / duree, 1), refus=codes)
    print(f"{nom:10}", r)
    return r


def propagation(admin):
    """Temps entre la création d'un module et la première affectation acceptée sur ce module."""
    delais = []
    for i in range(20):
        code = f"P{essai}{i}"
        _, module, _ = appeler("POST", "/api/modules", admin, dict(semestreId=SEMESTRE, code=code, intitule="Mesure " + code, credits=1,
                                                                 volumeCours=1, volumeTD=1, volumeTP=1))
        delais.append(attendre(lambda: creer(admin, module["id"], "propagation")[0] == 201, pas=0.02))
    r = dict(p50=centile(delais, 50), p95=centile(delais, 95))
    print("propagation", r)
    return r


def mesurer(version):
    if version == "v2":
        FICHIERS.extend(["-f", "compose.kafka.yaml"])
    admin = jeton("admin", ENV["ADMIN_PASSWORD"])
    # Contrôle de la version : seule la V2 a des projections
    if (appeler("GET", "/api/enseignements/projections", admin)[0] == 200) != (version == "v2"):
        sys.exit(f"La version démarrée n'est pas la {version}.")
    charge(admin, "chauffe", 300, 10)  # non retenu : la machine virtuelle Java optimise pendant ce temps
    m = dict(version=version, date=time.strftime("%Y-%m-%d %H:%M"), machine=f"{platform.system()}, {os.cpu_count()} cœurs",
             **{nom: charge(admin, nom, *SCENARIOS[nom]) for nom in ("nominal", "rafale")}, propagation=propagation(admin))
    compose("stop", "professeur-service")
    m["panne"] = charge(admin, "panne", *SCENARIOS["panne"])
    compose("start", "professeur-service")
    n = itertools.count()
    m["retablissement_s"] = round(attendre(lambda: creer(admin, DL, f"ret-{essai}-{next(n)}")[0] == 201, delai=180, pas=0.5) / 1000, 1)
    print("rétablissement", m["retablissement_s"], "s")
    MESURES.mkdir(parents=True, exist_ok=True)
    (MESURES / f"{version}.json").write_text(json.dumps(m, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def rapport():
    v1, v2 = (json.loads((MESURES / f"{v}.json").read_text(encoding="utf-8")) for v in ("v1", "v2"))
    print(f"V1 : {v1['date']}, V2 : {v2['date']}, {v2['machine']}\n")
    print("| Scénario | Mesure | V1 OpenFeign | V2 Kafka |\n|---|---|---|---|")
    for nom, (nombre, simultanees) in SCENARIOS.items():
        for cle, libelle, unite in (("succes", "Succès", " %"), ("p50", "p50", " ms"), ("p95", "p95", " ms"), ("debit", "Débit", " /s")):
            print(f"| {nom} ({nombre} demandes, {simultanees} simultanées) | {libelle} | {v1[nom][cle]}{unite} | {v2[nom][cle]}{unite} |")
    for cle in ("p50", "p95"):
        print(f"| module créé puis affecté | {cle} | {v1['propagation'][cle]} ms | {v2['propagation'][cle]} ms |")
    print(f"| professeur-service redémarré | premier succès | {v1['retablissement_s']} s | {v2['retablissement_s']} s |")


if len(sys.argv) != 2 or sys.argv[1] not in ("v1", "v2", "rapport"):
    sys.exit(__doc__)
rapport() if sys.argv[1] == "rapport" else mesurer(sys.argv[1])

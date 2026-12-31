"""Diagnostic en lecture presque seule : état des conteneurs, version active, Kafka, erreurs récentes.

Usage : python tests/diagnostic.py      depuis la racine du projet
Ne modifie rien. Les valeurs du fichier .env sont masquées dans la sortie.
"""
import re
import urllib.error
import urllib.request

from outils import *

SECRETS = sorted((v for v in ENV.values() if len(v) >= 6), key=len, reverse=True)


def masquer(texte):
    for s in SECRETS:
        texte = texte.replace(s, "***")
    return texte


def docker(*args):
    r = subprocess.run(["docker", *args], cwd=RACINE, capture_output=True, text=True, encoding="utf-8", errors="replace")
    return (r.stdout or "") + (r.stderr or "")


print("=== Conteneurs")
noms = []
for ligne in docker("ps", "-a", "--filter", "label=com.docker.compose.project=smartfaculty",
                    "--format", "{{.Names}}|{{.Status}}").splitlines():
    nom, _, statut = ligne.partition("|")
    noms.append(nom)
    print(f"{nom:45} {statut}")

print("\n=== Version active par service")
for nom in noms:
    env = docker("inspect", "--format", "{{range .Config.Env}}{{println .}}{{end}}", nom)
    if any(s in nom for s in ("filiere", "professeur", "enseignement")):
        print(f"{nom:45} {'V2 Kafka' if re.search('SPRING_PROFILES_ACTIVE=.*kafka', env) else 'V1 Feign'}")
    elif "pedagogique" in nom or "ai-service" in nom:
        cle = "clé OpenRouter présente" if re.search("OPENROUTER_API_KEY=.+", env) else "pas de clé OpenRouter"
        print(f"{nom:45} {'V2 Kafka' if 'KAFKA_ACTIF=true' in env else 'V1 HTTP'}{', ' + cle if 'ai-service' in nom else ''}")

print("\n=== Clé OpenRouter")
cle = ENV.get("OPENROUTER_API_KEY", "")
conteneur = next((n for n in noms if "ai-service" in n), None)
if not cle:
    print("absente du fichier .env : seul le modèle simulé est utilisable")
else:
    if cle != cle.strip(" '\"") or not cle.startswith("sk-or-"):
        print("forme inattendue : elle doit commencer par sk-or-, sans espace ni guillemet")
    if conteneur and f"OPENROUTER_API_KEY={cle}\n" not in docker("inspect", "--format", "{{range .Config.Env}}{{println .}}{{end}}", conteneur):
        print("ai-service utilise une autre clé que .env : relancer docker compose ... up -d")
    try:
        demande = urllib.request.Request("https://openrouter.ai/api/v1/key", headers={"Authorization": "Bearer " + cle})
        with urllib.request.urlopen(demande, timeout=20) as r:
            print("acceptée par OpenRouter, HTTP", r.status)
    except urllib.error.HTTPError as e:
        print("REFUSÉE par OpenRouter, HTTP", e.code, masquer(e.read().decode(errors="replace"))[:200])
        print("Créer une nouvelle clé sur https://openrouter.ai/keys, la mettre dans .env, puis relancer docker compose ... up -d")
    except OSError as e:
        print("OpenRouter injoignable depuis ce poste :", type(e).__name__)

print("\n=== Appels par la passerelle")
try:
    admin = jeton("admin", ENV["ADMIN_PASSWORD"])
    for chemin in ("/api/facultes", "/api/professeurs", "/api/enseignements", "/api/modules-pedagogiques", "/api/ai/models",
                   "/api/enseignements/projections"):
        s, corps, _ = appeler("GET", chemin, admin)
        print(f"{s} {chemin}", "" if s == 200 else corps.get("code"))
        if s == 200 and chemin.endswith("projections"):
            for p in corps:
                print("     ", p)
except Exception as ex:
    print("ECHEC de connexion :", type(ex).__name__, masquer(str(ex)))

print("\n=== Événements en attente d'envoi à Kafka (0 attendu)")
postgres = next((n for n in noms if "postgres" in n), None)
for base in ("filiere", "professeur", "enseignement", "pedagogique", "ai"):
    if postgres:
        print(f"{base:15}", docker("exec", postgres, "psql", "-U", "postgres", "-d", base + "_db", "-Atc",
              "select count(*) || ' en attente sur ' || (select count(*) from outbox) from outbox where publie_le is null").strip()[:200])

print("\n=== Topics Kafka")
kafka = next((n for n in noms if re.search(r"-kafka-\d+$", n)), None)
if kafka:
    print(docker("exec", kafka, "/opt/kafka/bin/kafka-topics.sh", "--bootstrap-server", "localhost:9092", "--list").strip()[:1500])
else:
    print("aucun conteneur Kafka")

# Messages normaux, sans conséquence
BRUIT = "DataProtection|LoadBalancerCaffeine|SpringDoc|Could not merge remote|__EFMigrations"
print("\n=== Dernières alertes")
for nom in noms:
    if "kafka" in nom or "bases" in nom or "postgres" in nom:
        continue
    lignes = [l for l in docker("logs", "--since", "15m", nom).splitlines()
              if re.search(r"\b(ERROR|WARN|fail:|warn:|crit:)|Exception", l) and not re.search(BRUIT, l)]
    for l in lignes[-4:]:
        print(f"[{nom.replace('smartfaculty-', '')}] {masquer(l)[:260]}")

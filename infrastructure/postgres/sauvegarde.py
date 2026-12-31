"""Sauvegarde et restauration des six bases SmartFaculty.

  python infrastructure/postgres/sauvegarde.py sauvegarder
  python infrastructure/postgres/sauvegarde.py restaurer sauvegardes/2026-12-31_0100

La restauration remplace les données actuelles : elle demande une confirmation.
"""
import pathlib, subprocess, sys, time

RACINE = pathlib.Path(__file__).resolve().parents[2]
SERVICES = {"filiere": "filiere-service", "professeur": "professeur-service", "enseignement": "enseignement-service",
            "security": "security-service", "pedagogique": "module-pedagogique-service", "ai": "ai-service"}


def compose(*args, **options):
    fichiers = ["-f", "compose.yaml", "-f", "compose.kafka.yaml"]
    return subprocess.run(["docker", "compose", *fichiers, *args], cwd=RACINE, check=True, **options)


def postgres(*commande, **options):
    return compose("exec", "-T", "-u", "postgres", "postgres", *commande, **options)


def sauvegarder():
    dossier = RACINE / "sauvegardes" / time.strftime("%Y-%m-%d_%H%M")
    dossier.mkdir(parents=True)
    for base in SERVICES:
        with open(dossier / f"{base}.dump", "wb") as f:
            postgres("pg_dump", "-Fc", f"{base}_db", stdout=f)
        print(f"{base:14}{(dossier / f'{base}.dump').stat().st_size // 1024} Ko")
    print("Sauvegarde :", dossier.relative_to(RACINE))


def restaurer(dossier):
    dumps = {base: dossier / f"{base}.dump" for base in SERVICES}
    absents = [str(d) for d in dumps.values() if not d.is_file()]
    if absents:
        sys.exit("Sauvegarde incomplète, il manque : " + ", ".join(absents))
    if input(f"Remplacer toutes les données actuelles par {dossier.name} ? Écrire oui : ") != "oui":
        sys.exit("Rien n'a été modifié.")
    compose("stop", *SERVICES.values(), "kafka")
    for base, dump in dumps.items():
        with open(dump, "rb") as f:
            postgres("pg_restore", "--clean", "--if-exists", "--single-transaction", "-d", f"{base}_db", stdin=f)
        if base != "security":  # tout l'historique repart vers Kafka ; les consommateurs ignorent ce qu'ils ont déjà traité
            postgres("psql", "-q", "-d", f"{base}_db", "-c", "update outbox set publie_le = null")
        print("restaurée :", base)
    # Kafka peut contenir des événements plus récents que la sauvegarde : il repart vide
    compose("rm", "-f", "kafka")
    subprocess.run(["docker", "volume", "rm", "-f", "smartfaculty_kafka-data"], check=True, capture_output=True)
    print("Terminé. Relancer maintenant la version voulue (docker compose ... up -d).")


if sys.argv[1:] == ["sauvegarder"]:
    sauvegarder()
elif len(sys.argv) == 3 and sys.argv[1] == "restaurer":
    restaurer(pathlib.Path(sys.argv[2]).resolve())
else:
    sys.exit(__doc__)

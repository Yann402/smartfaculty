#!/bin/sh
# Une base et un utilisateur par service : aucun service ne peut lire la base d'un autre.
# Rejouable : exécuté à chaque démarrage, il ne crée que ce qui manque.
set -eu
# Aligne PostgreSQL sur le .env actuel, même si le volume a été créé avec un autre mot de passe
psql -q -v ON_ERROR_STOP=1 -d postgres -v mdp="$POSTGRES_PASSWORD" <<'SQL'
ALTER USER postgres PASSWORD :'mdp';
SQL
creer() {
	psql -q -v ON_ERROR_STOP=1 -d postgres -v base="$1_db" -v util="$1_user" -v mdp="$2" <<'SQL'
SELECT format('CREATE USER %I', :'util') WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'util') \gexec
ALTER USER :"util" PASSWORD :'mdp';
SELECT format('CREATE DATABASE %I OWNER %I', :'base', :'util')
  WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'base') \gexec
REVOKE CONNECT ON DATABASE :"base" FROM PUBLIC;
SQL
	echo "base $1_db prête"
}
creer filiere "$FILIERE_DB_PASSWORD"
creer professeur "$PROFESSEUR_DB_PASSWORD"
creer enseignement "$ENSEIGNEMENT_DB_PASSWORD"
creer security "$SECURITY_DB_PASSWORD"
creer pedagogique "$PEDAGOGIQUE_DB_PASSWORD"
creer ai "$AI_DB_PASSWORD"

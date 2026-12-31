CREATE TABLE compte (
    id               UUID PRIMARY KEY,
    nom_utilisateur  VARCHAR(60)  NOT NULL,
    nom_affiche      VARCHAR(150) NOT NULL,
    email            VARCHAR(150) NOT NULL,
    mot_de_passe     VARCHAR(200) NOT NULL, -- haché (bcrypt), jamais en clair
    professeur_id    UUID,                  -- fiche dans professeur-service, simple référence
    actif            BOOLEAN      NOT NULL,
    version          BIGINT       NOT NULL,
    cree_le          TIMESTAMPTZ  NOT NULL,
    modifie_le       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_compte_nom UNIQUE (nom_utilisateur),
    CONSTRAINT uk_compte_email UNIQUE (email)
);

CREATE TABLE compte_role (
    compte_id  UUID        NOT NULL REFERENCES compte (id),
    role       VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN_GLOBAL', 'ADMIN_FACULTE', 'COORDINATEUR', 'ENSEIGNANT', 'ETUDIANT')),
    PRIMARY KEY (compte_id, role)
);

-- Périmètre académique : identifiants appartenant à filiere-service
CREATE TABLE compte_faculte (
    compte_id   UUID NOT NULL REFERENCES compte (id),
    faculte_id  UUID NOT NULL,
    PRIMARY KEY (compte_id, faculte_id)
);

CREATE TABLE compte_filiere (
    compte_id   UUID NOT NULL REFERENCES compte (id),
    filiere_id  UUID NOT NULL,
    PRIMARY KEY (compte_id, filiere_id)
);

CREATE TABLE journal_securite (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    date_evenement  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    acteur          VARCHAR(60)  NOT NULL,
    action          VARCHAR(40)  NOT NULL,
    cible           VARCHAR(60),
    correlation_id  VARCHAR(64)
);

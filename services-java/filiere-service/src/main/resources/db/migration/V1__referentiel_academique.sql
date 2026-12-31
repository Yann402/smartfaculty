-- Faculté 1-N Département 1-N Filière 1-N Semestre 1-N Module
CREATE TABLE faculte (
    id          UUID PRIMARY KEY,
    code        VARCHAR(30)  NOT NULL,
    nom         VARCHAR(150) NOT NULL,
    ville       VARCHAR(100) NOT NULL,
    statut      VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'ARCHIVE')),
    version     BIGINT       NOT NULL,
    cree_le     TIMESTAMPTZ  NOT NULL,
    modifie_le  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_faculte_code UNIQUE (code)
);

CREATE TABLE departement (
    id          UUID PRIMARY KEY,
    faculte_id  UUID         NOT NULL REFERENCES faculte (id),
    code        VARCHAR(30)  NOT NULL,
    nom         VARCHAR(150) NOT NULL,
    statut      VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'ARCHIVE')),
    version     BIGINT       NOT NULL,
    cree_le     TIMESTAMPTZ  NOT NULL,
    modifie_le  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_departement_code UNIQUE (faculte_id, code)
);

CREATE TABLE filiere (
    id              UUID PRIMARY KEY,
    departement_id  UUID         NOT NULL REFERENCES departement (id),
    code            VARCHAR(30)  NOT NULL,
    intitule        VARCHAR(150) NOT NULL,
    niveau          VARCHAR(30)  NOT NULL,
    statut          VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'ARCHIVE')),
    version         BIGINT       NOT NULL,
    cree_le         TIMESTAMPTZ  NOT NULL,
    modifie_le      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_filiere_code UNIQUE (departement_id, code)
);

CREATE TABLE semestre (
    id          UUID PRIMARY KEY,
    filiere_id  UUID         NOT NULL REFERENCES filiere (id),
    numero      INTEGER      NOT NULL CHECK (numero BETWEEN 1 AND 12),
    intitule    VARCHAR(150) NOT NULL,
    statut      VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'ARCHIVE')),
    version     BIGINT       NOT NULL,
    cree_le     TIMESTAMPTZ  NOT NULL,
    modifie_le  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_semestre_numero UNIQUE (filiere_id, numero)
);

CREATE TABLE module (
    id            UUID PRIMARY KEY,
    semestre_id   UUID         NOT NULL REFERENCES semestre (id),
    code          VARCHAR(30)  NOT NULL,
    intitule      VARCHAR(150) NOT NULL,
    credits       INTEGER      NOT NULL CHECK (credits > 0),
    volume_cours  INTEGER      NOT NULL CHECK (volume_cours >= 0),
    volume_td     INTEGER      NOT NULL CHECK (volume_td >= 0),
    volume_tp     INTEGER      NOT NULL CHECK (volume_tp >= 0),
    statut        VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'ARCHIVE')),
    version       BIGINT       NOT NULL,
    cree_le       TIMESTAMPTZ  NOT NULL,
    modifie_le    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_module_code UNIQUE (semestre_id, code)
);

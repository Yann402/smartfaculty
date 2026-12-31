CREATE TABLE grade (
    id          UUID PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL,
    libelle     VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL,
    cree_le     TIMESTAMPTZ  NOT NULL,
    modifie_le  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_grade_code UNIQUE (code)
);

CREATE TABLE specialite (
    id          UUID PRIMARY KEY,
    libelle     VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL,
    cree_le     TIMESTAMPTZ  NOT NULL,
    modifie_le  TIMESTAMPTZ  NOT NULL
);
CREATE UNIQUE INDEX uk_specialite_libelle ON specialite (lower(libelle));

CREATE TABLE professeur (
    id                   UUID PRIMARY KEY,
    matricule            VARCHAR(30)  NOT NULL,
    nom                  VARCHAR(100) NOT NULL,
    prenom               VARCHAR(100) NOT NULL,
    email_professionnel  VARCHAR(150) NOT NULL,
    grade_id             UUID         NOT NULL REFERENCES grade (id),
    user_id              UUID,        -- compte dans security-service : simple référence, pas de clé étrangère
    statut               VARCHAR(10)  NOT NULL CHECK (statut IN ('ACTIF', 'INACTIF')),
    version              BIGINT       NOT NULL,
    cree_le              TIMESTAMPTZ  NOT NULL,
    modifie_le           TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_professeur_matricule UNIQUE (matricule),
    CONSTRAINT uk_professeur_email UNIQUE (email_professionnel),
    CONSTRAINT uk_professeur_user UNIQUE (user_id)
);

CREATE TABLE professeur_specialite (
    professeur_id  UUID NOT NULL REFERENCES professeur (id),
    specialite_id  UUID NOT NULL REFERENCES specialite (id),
    PRIMARY KEY (professeur_id, specialite_id)
);

-- faculte_id et departement_id référencent filiere-service : contrôlés par API/événements, pas par SQL
CREATE TABLE affiliation (
    id              UUID PRIMARY KEY,
    professeur_id   UUID        NOT NULL REFERENCES professeur (id),
    faculte_id      UUID        NOT NULL,
    departement_id  UUID,
    date_debut      DATE        NOT NULL,
    date_fin        DATE,
    version         BIGINT      NOT NULL,
    cree_le         TIMESTAMPTZ NOT NULL,
    modifie_le      TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_affiliation_dates CHECK (date_fin IS NULL OR date_fin >= date_debut)
);
CREATE INDEX ix_affiliation_professeur ON affiliation (professeur_id);
CREATE INDEX ix_affiliation_faculte ON affiliation (faculte_id);

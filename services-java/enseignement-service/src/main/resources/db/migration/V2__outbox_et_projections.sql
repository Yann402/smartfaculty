-- Transactional Outbox : l'événement est écrit dans la même transaction que la modification métier,
-- puis un relais l'envoie à Kafka. Utilisée uniquement avec le profil "kafka" (V2).
CREATE TABLE outbox (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id           UUID         NOT NULL UNIQUE,
    topic              VARCHAR(100) NOT NULL,
    aggregate_id       UUID         NOT NULL,
    aggregate_version  BIGINT       NOT NULL,
    contenu            TEXT         NOT NULL,
    cree_le            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    publie_le          TIMESTAMPTZ
);
CREATE INDEX ix_outbox_en_attente ON outbox (id) WHERE publie_le IS NULL;
CREATE INDEX ix_outbox_agregat ON outbox (aggregate_id, aggregate_version);

-- Copies locales alimentées par Kafka. Elles ne sont pas la source de vérité et peuvent être reconstruites.
CREATE TABLE projection_module (
    module_id    UUID PRIMARY KEY,
    code         VARCHAR(30)  NOT NULL,
    intitule     VARCHAR(150) NOT NULL,
    semestre_id  UUID         NOT NULL,
    filiere_id   UUID         NOT NULL,
    faculte_id   UUID         NOT NULL,
    statut       VARCHAR(10)  NOT NULL,
    version      BIGINT       NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE projection_professeur (
    professeur_id  UUID PRIMARY KEY,
    nom_affiche    VARCHAR(210) NOT NULL,
    affiliations   TEXT         NOT NULL, -- JSON : faculteId, dateDebut, dateFin
    statut         VARCHAR(10)  NOT NULL,
    version        BIGINT       NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL
);

-- Inbox : un eventId déjà présent n'est pas traité une seconde fois
CREATE TABLE evenement_traite (
    event_id   UUID PRIMARY KEY,
    traite_le  TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE enseignement ADD COLUMN motif_reexamen VARCHAR(40);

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

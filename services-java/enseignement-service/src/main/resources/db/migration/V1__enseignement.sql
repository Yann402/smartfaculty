-- module_id et professeur_id appartiennent à d'autres services : aucune clé étrangère possible ni voulue.
-- semestre_id, filiere_id et faculte_id sont copiés à la création pour filtrer sans appel distant.
CREATE TABLE enseignement (
    id                   UUID PRIMARY KEY,
    module_id            UUID         NOT NULL,
    professeur_id        UUID         NOT NULL,
    semestre_id          UUID         NOT NULL,
    filiere_id           UUID         NOT NULL,
    faculte_id           UUID         NOT NULL,
    annee_universitaire  VARCHAR(9)   NOT NULL,
    type                 VARCHAR(10)  NOT NULL CHECK (type IN ('COURS', 'TD', 'TP')),
    groupe               VARCHAR(30),
    volume_horaire       INTEGER      NOT NULL CHECK (volume_horaire > 0),
    statut               VARCHAR(15)  NOT NULL CHECK (statut IN ('ACTIVE', 'ANNULEE', 'A_REEXAMINER')),
    version              BIGINT       NOT NULL,
    cree_le              TIMESTAMPTZ  NOT NULL,
    modifie_le           TIMESTAMPTZ  NOT NULL
);

-- Anti-doublon : coalesce car deux NULL sont considérés comme différents par un index unique.
-- Une affectation annulée ne bloque pas une nouvelle création.
CREATE UNIQUE INDEX uk_enseignement
    ON enseignement (module_id, professeur_id, annee_universitaire, type, coalesce(groupe, ''))
    WHERE statut <> 'ANNULEE';
CREATE INDEX ix_enseignement_professeur ON enseignement (professeur_id, annee_universitaire);

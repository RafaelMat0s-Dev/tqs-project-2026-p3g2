ALTER TABLE fleet_vehicle ADD COLUMN maintenance_pending BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE maintenance_ticket (
    id           UUID PRIMARY KEY,
    vehicle_id   UUID         NOT NULL,
    vehicle_code VARCHAR(64)  NOT NULL,
    severity     VARCHAR(16)  NOT NULL CHECK (severity IN ('CRITICAL', 'NORMAL', 'PLANNED')),
    description  VARCHAR(500) NOT NULL,
    state        VARCHAR(16)  NOT NULL CHECK (state IN ('OPEN')),
    opened_at    TIMESTAMPTZ  NOT NULL,
    deadline     TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX maintenance_ticket_one_open_per_vehicle ON maintenance_ticket (vehicle_id) WHERE state = 'OPEN';
CREATE INDEX maintenance_ticket_open_by_deadline ON maintenance_ticket (deadline) WHERE state = 'OPEN';

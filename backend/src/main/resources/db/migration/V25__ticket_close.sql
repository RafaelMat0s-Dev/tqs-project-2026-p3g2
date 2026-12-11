ALTER TABLE maintenance_ticket DROP CONSTRAINT maintenance_ticket_state_check;
ALTER TABLE maintenance_ticket ADD CONSTRAINT maintenance_ticket_state_check
    CHECK (state IN ('OPEN', 'CLOSED'));

ALTER TABLE maintenance_ticket ADD COLUMN closed_at TIMESTAMPTZ NULL;
ALTER TABLE maintenance_ticket ADD COLUMN resolution VARCHAR(500) NULL;

ALTER TABLE maintenance_ticket ADD CONSTRAINT maintenance_ticket_closed_at_when_closed
    CHECK ((state = 'OPEN') = (closed_at IS NULL));
ALTER TABLE maintenance_ticket ADD CONSTRAINT maintenance_ticket_resolution_when_closed
    CHECK ((state = 'OPEN') = (resolution IS NULL));

CREATE INDEX maintenance_ticket_closed_at ON maintenance_ticket (closed_at) WHERE state = 'CLOSED';

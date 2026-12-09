ALTER TABLE maintenance_ticket ADD COLUMN assignee_id UUID;
ALTER TABLE maintenance_ticket ADD COLUMN assignee_name VARCHAR(120);
ALTER TABLE maintenance_ticket ADD CONSTRAINT maintenance_ticket_assignee_complete
    CHECK ((assignee_id IS NULL) = (assignee_name IS NULL));
CREATE INDEX maintenance_ticket_open_by_assignee ON maintenance_ticket (assignee_id, deadline) WHERE state = 'OPEN';

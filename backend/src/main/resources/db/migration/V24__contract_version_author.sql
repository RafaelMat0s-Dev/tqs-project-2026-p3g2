ALTER TABLE contract_version
    ADD COLUMN published_by VARCHAR(120),
    ADD COLUMN published_at TIMESTAMPTZ;

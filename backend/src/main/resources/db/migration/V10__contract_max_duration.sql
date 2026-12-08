ALTER TABLE contract_version
    ADD COLUMN max_duration_minutes INTEGER NOT NULL DEFAULT 240
        CHECK (max_duration_minutes BETWEEN 30 AND 480);

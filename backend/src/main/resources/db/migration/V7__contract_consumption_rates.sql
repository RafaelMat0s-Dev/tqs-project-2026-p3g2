ALTER TABLE contract_version
    ADD COLUMN consumption_hundredths_per_km INTEGER NOT NULL DEFAULT 150
        CHECK (consumption_hundredths_per_km >= 0),
    ADD COLUMN consumption_hundredths_per_climb_meter INTEGER NOT NULL DEFAULT 6
        CHECK (consumption_hundredths_per_climb_meter >= 0);

ALTER TABLE contract_version
    ALTER COLUMN consumption_hundredths_per_km DROP DEFAULT,
    ALTER COLUMN consumption_hundredths_per_climb_meter DROP DEFAULT;

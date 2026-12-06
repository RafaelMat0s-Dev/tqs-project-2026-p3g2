ALTER TABLE contract_version
    ADD COLUMN autonomy_margin_tenths_pp INTEGER NOT NULL DEFAULT 150
        CHECK (autonomy_margin_tenths_pp BETWEEN 0 AND 1000);

ALTER TABLE contract_version
    ALTER COLUMN autonomy_margin_tenths_pp DROP DEFAULT;

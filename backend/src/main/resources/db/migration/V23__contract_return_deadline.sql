-- BR5 (especificação §3.2): hora-limite 18h00 e ida e volta a 15 km/h. O DEFAULT só preenche as versões que já existem.
ALTER TABLE contract_version
    ADD COLUMN return_deadline TIME NOT NULL DEFAULT '18:00',
    ADD COLUMN round_trip_speed_kmh INTEGER NOT NULL DEFAULT 15
        CHECK (round_trip_speed_kmh BETWEEN 1 AND 100);

ALTER TABLE contract_version
    ALTER COLUMN return_deadline DROP DEFAULT,
    ALTER COLUMN round_trip_speed_kmh DROP DEFAULT;

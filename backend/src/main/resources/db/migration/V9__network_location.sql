CREATE TABLE network_location (
    code      VARCHAR(64)      PRIMARY KEY CHECK (code ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    name      VARCHAR(120)     NOT NULL CHECK (btrim(name) <> ''),
    kind      VARCHAR(20)      NOT NULL CHECK (kind IN ('HUB', 'POINT_OF_INTEREST')),
    latitude  DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    docks     SMALLINT,
    CONSTRAINT network_location_hub_docks_4_to_40
        CHECK (kind <> 'HUB' OR (docks IS NOT NULL AND docks BETWEEN 4 AND 40)),
    CONSTRAINT network_location_poi_without_docks
        CHECK (kind <> 'POINT_OF_INTEREST' OR docks IS NULL)
);

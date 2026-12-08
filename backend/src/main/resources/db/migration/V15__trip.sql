CREATE TABLE trip_trip (
    id                     UUID PRIMARY KEY,
    reservation_id         UUID         NOT NULL UNIQUE,
    vehicle_id             UUID         NOT NULL,
    vehicle_code           VARCHAR(64)  NOT NULL,
    guest_id               VARCHAR(64)  NOT NULL,
    started_at             TIMESTAMPTZ  NOT NULL,
    origin_hub_code        VARCHAR(64)  NOT NULL,
    destination_code       VARCHAR(64),
    return_required_pp     NUMERIC(5,1) CHECK (return_required_pp >= 0),
    return_warning_at      TIMESTAMPTZ,
    return_warning_battery SMALLINT     CHECK (return_warning_battery BETWEEN 0 AND 100),
    CONSTRAINT trip_trip_warning_complete
        CHECK ((return_warning_at IS NULL) = (return_warning_battery IS NULL))
);

CREATE INDEX trip_trip_awaiting_return_warning ON trip_trip (vehicle_code, started_at DESC)
    WHERE return_required_pp IS NOT NULL AND return_warning_at IS NULL;

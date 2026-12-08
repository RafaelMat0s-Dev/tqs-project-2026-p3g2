CREATE TABLE booking_reservation (
    id                       UUID PRIMARY KEY,
    vehicle_id               UUID NOT NULL,
    guest_id                 VARCHAR(64) NOT NULL,
    starts_at                TIMESTAMPTZ NOT NULL,
    expires_at               TIMESTAMPTZ NOT NULL,
    ends_at                  TIMESTAMPTZ NOT NULL,
    status                   VARCHAR(16) NOT NULL CHECK (status IN ('RESERVED', 'CONVERTED', 'EXPIRED')),
    deposit_cents            BIGINT NOT NULL,
    payment_authorization_id VARCHAR(64),
    contract_version         INT NOT NULL,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (ends_at > starts_at),
    CONSTRAINT booking_reservation_no_overlap EXCLUDE USING gist (
        vehicle_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status IN ('RESERVED', 'CONVERTED'))
);

CREATE UNIQUE INDEX booking_reservation_one_active_per_guest
    ON booking_reservation (guest_id) WHERE status IN ('RESERVED', 'CONVERTED');

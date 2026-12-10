ALTER TABLE booking_reservation DROP CONSTRAINT booking_reservation_status_check;

ALTER TABLE booking_reservation
    ADD CONSTRAINT booking_reservation_status_check
        CHECK (status IN ('RESERVED', 'CONVERTED', 'EXPIRED', 'CANCELLED', 'COMPLETED'));

CREATE TABLE trip_return (
    trip_id          UUID PRIMARY KEY REFERENCES trip_trip (id),
    hub_code         VARCHAR(64) NOT NULL,
    started_at       TIMESTAMPTZ NOT NULL,
    ended_at         TIMESTAMPTZ NOT NULL,
    contract_version INTEGER     NOT NULL CHECK (contract_version >= 1),
    charged_minutes  BIGINT      NOT NULL CHECK (charged_minutes >= 0),
    unlock_fee_cents BIGINT      NOT NULL CHECK (unlock_fee_cents >= 0),
    time_cents       BIGINT      NOT NULL CHECK (time_cents >= 0),
    charge_cents     BIGINT      NOT NULL,
    CONSTRAINT trip_return_ends_after_start CHECK (ended_at >= started_at),
    CONSTRAINT trip_return_charge_is_the_sum CHECK (charge_cents = unlock_fee_cents + time_cents)
);

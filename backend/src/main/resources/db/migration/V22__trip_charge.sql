ALTER TABLE trip_return
    ADD COLUMN surcharge_minutes BIGINT NOT NULL DEFAULT 0 CHECK (surcharge_minutes >= 0),
    ADD COLUMN surcharge_cents   BIGINT NOT NULL DEFAULT 0 CHECK (surcharge_cents >= 0);

ALTER TABLE trip_return DROP CONSTRAINT trip_return_charge_is_the_sum;

ALTER TABLE trip_return
    ADD CONSTRAINT trip_return_charge_is_the_sum
        CHECK (charge_cents = unlock_fee_cents + time_cents + surcharge_cents);

CREATE TABLE payment_charge (
    trip_id          UUID PRIMARY KEY,
    guest_id         VARCHAR(64)  NOT NULL,
    authorization_id VARCHAR(128),
    charge_cents     BIGINT       NOT NULL CHECK (charge_cents >= 0),
    deposit_cents    BIGINT       NOT NULL CHECK (deposit_cents >= 0),
    captured_cents   BIGINT       NOT NULL CHECK (captured_cents >= 0),
    released_cents   BIGINT       NOT NULL CHECK (released_cents >= 0),
    extra_cents      BIGINT       NOT NULL CHECK (extra_cents >= 0),
    status           VARCHAR(16)  NOT NULL CHECK (status IN ('SETTLING', 'CAPTURED', 'CHARGED', 'PENDING', 'FAILED')),
    attempts         INTEGER      NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    last_error       VARCHAR(500),
    created_at       TIMESTAMPTZ  NOT NULL,
    next_attempt_at  TIMESTAMPTZ  NOT NULL,
    settled_at       TIMESTAMPTZ,
    CONSTRAINT payment_charge_capture_within_deposit CHECK (captured_cents + released_cents = deposit_cents),
    CONSTRAINT payment_charge_covers_the_charge CHECK (captured_cents + extra_cents = charge_cents),
    CONSTRAINT payment_charge_settled_when_final
        CHECK ((status IN ('CAPTURED', 'CHARGED', 'PENDING')) = (settled_at IS NOT NULL))
);

CREATE INDEX payment_charge_guest_idx ON payment_charge (guest_id, created_at DESC);

CREATE INDEX payment_charge_retry_idx ON payment_charge (next_attempt_at)
    WHERE status IN ('SETTLING', 'FAILED');

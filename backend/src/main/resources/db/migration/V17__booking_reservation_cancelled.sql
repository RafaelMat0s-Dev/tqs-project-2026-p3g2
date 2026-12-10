ALTER TABLE booking_reservation DROP CONSTRAINT booking_reservation_status_check;

ALTER TABLE booking_reservation
    ADD CONSTRAINT booking_reservation_status_check
        CHECK (status IN ('RESERVED', 'CONVERTED', 'EXPIRED', 'CANCELLED'));

ALTER TABLE booking_reservation ADD COLUMN cancelled_at TIMESTAMPTZ NULL;

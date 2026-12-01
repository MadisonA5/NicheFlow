-- Declined requests are terminal and no longer reserve a listing's time.
ALTER TABLE bookings
    DROP CONSTRAINT ck_bookings_status;

ALTER TABLE bookings
    ADD CONSTRAINT ck_bookings_status CHECK (
        status IN ('PENDING', 'ACCEPTED', 'CONFIRMED', 'COMPLETED',
                   'CANCELLED', 'DECLINED')
    );

ALTER TABLE bookings
    DROP CONSTRAINT ex_bookings_listing_window;

ALTER TABLE bookings
    ADD CONSTRAINT ex_bookings_listing_window
    EXCLUDE USING gist (
        listing_id WITH =,
        tstzrange(start_time, end_time, '[)') WITH &&
    )
    WHERE (status NOT IN ('CANCELLED', 'DECLINED'));

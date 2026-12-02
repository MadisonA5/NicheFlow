ALTER TABLE listings
    ADD COLUMN time_zone VARCHAR(64) NOT NULL DEFAULT 'UTC';

ALTER TABLE bookings
    ADD COLUMN price_per_hour NUMERIC(10, 2),
    ADD COLUMN total_price NUMERIC(10, 2),
    ADD COLUMN time_zone VARCHAR(64);

UPDATE bookings booking
SET price_per_hour = ROUND(listing.price / 24, 2),
    total_price = listing.price * GREATEST(
        1,
        CEIL(EXTRACT(EPOCH FROM (booking.end_time - booking.start_time)) / 86400)
    ),
    time_zone = listing.time_zone
FROM listings listing
WHERE listing.id = booking.listing_id;

ALTER TABLE bookings
    ALTER COLUMN price_per_hour SET NOT NULL,
    ALTER COLUMN total_price SET NOT NULL,
    ALTER COLUMN time_zone SET NOT NULL;

UPDATE listings
SET price = ROUND(price / 24, 2);

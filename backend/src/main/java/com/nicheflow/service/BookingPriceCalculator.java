/**
 * This program computes what a booking costs at the listing's hourly
 * rate. Partial hours are rounded up.
 *
 * File:   BookingPriceCalculator.java
 * Course: AUCSC 325
 */
package com.nicheflow.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

public final class BookingPriceCalculator {

    private static final long SECONDS_PER_HOUR = Duration.ofHours(1)
            .toSeconds();

    /**
     * BookingPriceCalculator - This function hides the constructor.
     * Callers use totalPrice.
     */
    private BookingPriceCalculator() {
    }

    /**
     * totalPrice - This function returns the price of a booking at the
     * given hourly rate.
     *
     * Parameters:
     * pricePerHour - The listing hourly rate
     * startTime - The UTC instant the booking starts
     * endTime - The UTC instant the booking ends, after startTime
     *
     * Return - The total, with scale 2
     *
     * Return - The total, with scale 2
     */
    public static BigDecimal totalPrice(BigDecimal pricePerHour,
            Instant startTime, Instant endTime) {
        return pricePerHour.multiply(BigDecimal.valueOf(hours(startTime,
                endTime))).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * hours - This function counts billed hours, rounding any partial
     * hour up.
     *
     * Parameters:
     * startTime - The UTC instant the booking starts
     * endTime - The UTC instant the booking ends
     *
     * Return - The number of hours to charge
     */
    static long hours(Instant startTime, Instant endTime) {
        long seconds = Duration.between(startTime, endTime).toSeconds();
        return Math.max(1, Math.ceilDiv(seconds, SECONDS_PER_HOUR));
    }
}

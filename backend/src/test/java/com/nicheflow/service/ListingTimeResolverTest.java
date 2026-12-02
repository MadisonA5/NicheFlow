package com.nicheflow.service;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.nicheflow.exception.InvalidBookingException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListingTimeResolverTest {

    private final ListingTimeResolver resolver = new ListingTimeResolver();

    @Test
    void resolvesSameDayTimesInTheListingTimezone() {
        Instant start = resolver.resolve(
                LocalDateTime.parse("2023-07-15T10:00"),
                "America/Edmonton");
        Instant end = resolver.resolve(
                LocalDateTime.parse("2023-07-15T11:00"),
                "America/Edmonton");

        assertThat(start).isEqualTo(Instant.parse("2023-07-15T16:00:00Z"));
        assertThat(end).isEqualTo(Instant.parse("2023-07-15T17:00:00Z"));
    }

    @Test
    void rejectsLocalTimesSkippedByDaylightSaving() {
        assertThatThrownBy(() -> resolver.resolve(
                LocalDateTime.parse("2023-03-12T02:30"),
                "America/Edmonton"))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("daylight-saving");
    }

    @Test
    void rejectsAmbiguousLocalTimesDuringDaylightSaving() {
        assertThatThrownBy(() -> resolver.resolve(
                LocalDateTime.parse("2023-11-05T01:30"),
                "America/Edmonton"))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("daylight-saving");
    }
}

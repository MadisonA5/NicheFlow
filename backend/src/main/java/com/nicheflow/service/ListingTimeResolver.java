package com.nicheflow.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Component;

import com.nicheflow.exception.InvalidBookingException;

@Component
public class ListingTimeResolver {

    public Instant resolve(LocalDateTime localTime, String timeZone) {
        ZoneId zone;
        try {
            zone = ZoneId.of(timeZone);
        } catch (RuntimeException exception) {
            throw new InvalidBookingException("Listing time zone is invalid");
        }

        List<ZoneOffset> offsets = zone.getRules().getValidOffsets(localTime);
        if (offsets.size() != 1) {
            throw new InvalidBookingException(
                    "Selected time is invalid because of a daylight-saving transition");
        }
        return localTime.toInstant(offsets.get(0));
    }

    public void validate(String timeZone) {
        try {
            ZoneId.of(timeZone);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Time zone must be a valid IANA time zone");
        }
    }
}

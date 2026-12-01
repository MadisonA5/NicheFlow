package com.nicheflow.service;

import java.time.Instant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "nicheflow.booking-completion.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class BookingCompletionScheduler {

    private final BookingService bookingService;

    public BookingCompletionScheduler(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(
            fixedDelayString =
                    "${nicheflow.booking-completion.fixed-delay-ms:60000}",
            initialDelayString =
                    "${nicheflow.booking-completion.initial-delay-ms:60000}")
    public void completeExpiredBookings() {
        bookingService.completeExpiredBookings(Instant.now());
    }
}

package com.nicheflow.dto;

import java.util.List;

public record AccountResponse(
        List<ListingOwnerResponse> listings,
        List<AccountBookingResponse> bookings) {
}

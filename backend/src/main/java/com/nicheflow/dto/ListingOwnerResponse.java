package com.nicheflow.dto;

import java.math.BigDecimal;
import java.util.Map;

import com.nicheflow.model.Listing;
import com.nicheflow.repository.ReviewRepository.ListingRatingSummary;

public record ListingOwnerResponse(Long id, String title, String category,
        BigDecimal price, String location, String description,
        String accessInstructions, Long supplierId, boolean active,
        Double averageRating, long reviewCount, String timeZone) {

    public static ListingOwnerResponse from(Listing listing,
            Map<Long, ListingRatingSummary> ratingSummaries) {
        ListingRatingSummary summary = ratingSummaries.get(listing.getId());
        return new ListingOwnerResponse(listing.getId(), listing.getTitle(),
                listing.getCategory(), listing.getPrice(),
                listing.getLocation(), listing.getDescription(),
                listing.getAccessInstructions(), listing.getSupplier().getId(),
                listing.isActive(),
                summary == null ? null : summary.getAverageRating(),
                summary == null ? 0L : summary.getReviewCount(),
                listing.getTimeZone());
    }
}

package com.nicheflow.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.nicheflow.model.Booking;
import com.nicheflow.repository.ReviewRepository.UserRatingSummary;

public record AccountBookingResponse(
        Long id,
        Long listingId,
        String listingTitle,
        String location,
        BigDecimal price,
        Long customerId,
        String customerName,
        String status,
        Instant startTime,
        Instant endTime,
        BigDecimal refundAmount,
        BigDecimal pricePerHour,
        BigDecimal totalPrice,
        String timeZone,
        Double callerCustomerAverageRating,
        long callerCustomerReviewCount,
        Double customerAverageRating,
        long customerReviewCount,
        boolean reviewedByCaller) {

    /**
     * from - This function copies the public booking fields for a
     * customer's own account view, with no ADM-02 customer standing
     * attached since that is only shown to the listing's supplier.
     *
     * Parameters:
     * booking - The stored booking to project
     * reviewedByCaller - Whether the JWT caller has already left a
     *     review on this booking, already looked up in bulk so the
     *     account page need not probe each booking individually
     */
    public static AccountBookingResponse from(Booking booking,
            boolean reviewedByCaller) {
        return from(booking, null, 0L, reviewedByCaller);
    }

    /**
     * from - This function copies the public booking fields, plus
     * the customer's already-summarized ADM-02 standing: the average
     * rating and count of reviews suppliers have left about them,
     * shown to the listing's supplier so they can judge a request
     * (including a still-PENDING one) before accepting it.
     *
     * Parameters:
     * booking - The stored booking to project
     * customerAverageRating - The mean of every rating this
     *     customer has received, or null when they have none
     * customerReviewCount - How many reviews were averaged
     * reviewedByCaller - Whether the JWT caller has already left a
     *     review on this booking
     */
    public static AccountBookingResponse from(Booking booking,
            Double customerAverageRating, long customerReviewCount,
            boolean reviewedByCaller) {
        return from(booking, customerAverageRating, customerReviewCount,
                reviewedByCaller, null);
    }

    public static AccountBookingResponse from(Booking booking,
            Double customerAverageRating, long customerReviewCount,
            boolean reviewedByCaller,
            UserRatingSummary callerCustomerRating) {
        return new AccountBookingResponse(
                booking.getId(),
                booking.getListing().getId(),
                booking.getListing().getTitle(),
                booking.getListing().getLocation(),
                booking.getPricePerHour(),
                booking.getCustomer().getId(),
                booking.getCustomer().getName(),
                booking.getStatus().name(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getRefundAmount(),
                booking.getPricePerHour(),
                booking.getTotalPrice(),
                booking.getTimeZone(),
                callerCustomerRating == null ? null
                        : callerCustomerRating.getAverageRating(),
                callerCustomerRating == null ? 0
                        : callerCustomerRating.getReviewCount(),
                customerAverageRating,
                customerReviewCount,
                reviewedByCaller);
    }

    public static AccountBookingResponse from(Booking booking,
            UserRatingSummary customerRating, boolean reviewedByCaller,
            UserRatingSummary callerCustomerRating) {
        return from(booking,
                customerRating == null ? null : customerRating.getAverageRating(),
                customerRating == null ? 0 : customerRating.getReviewCount(),
                reviewedByCaller, callerCustomerRating);
    }
}

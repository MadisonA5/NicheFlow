package com.nicheflow.dto;

public record ListingPhotoResponse(Long id, String url) {

    public static ListingPhotoResponse from(Long listingId, Long photoId) {
        return new ListingPhotoResponse(photoId,
                "/api/listings/" + listingId + "/photos/" + photoId);
    }
}

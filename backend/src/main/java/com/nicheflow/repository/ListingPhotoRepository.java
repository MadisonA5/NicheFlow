package com.nicheflow.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nicheflow.model.ListingPhoto;

public interface ListingPhotoRepository
        extends JpaRepository<ListingPhoto, Long> {

    List<ListingPhoto> findByListingIdOrderByIdAsc(Long listingId);

    Optional<ListingPhoto> findByIdAndListingId(Long id, Long listingId);

    long countByListingId(Long listingId);
}

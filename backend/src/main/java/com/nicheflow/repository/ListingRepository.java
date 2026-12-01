/**
 * This program is the Spring Data access point for the listings table
 * so LST-01 can persist listings and LST-02 can search active ones
 * without writing SQL in the service.
 *
 * File:   ListingRepository.java
 * Course: AUCSC 325 
 *    
 */
package com.nicheflow.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nicheflow.model.Listing;

public interface ListingRepository extends JpaRepository<Listing, Long> {

    /**
     * Loads every listing owned by the specified supplier, including
     * inactive listings for the supplier account page.
     */
    @Query("""
            SELECT listing FROM Listing listing
            JOIN FETCH listing.supplier
            WHERE listing.supplier.id = :supplierId
            ORDER BY listing.id DESC
            """)
    List<Listing> findAllBySupplierId(@Param("supplierId") Long supplierId);

    /**
     * findByIdForUpdate - This function loads a listing under a
     * PESSIMISTIC_WRITE lock so a booking create and a blackout
     * create on the same listing serialize instead of each reading
     * the other's table before either has committed.
     *
     * Parameters:
     * listingId - The listing to lock
     *
     * Return - The listing, locked for the rest of this transaction
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT listing FROM Listing listing WHERE listing.id = :listingId")
    Optional<Listing> findByIdForUpdate(@Param("listingId") Long listingId);

    @Query("""
            SELECT listing FROM Listing listing
            JOIN FETCH listing.supplier
            WHERE listing.id = :listingId
              AND listing.active = true
            """)
    Optional<Listing> findActiveById(@Param("listingId") Long listingId);

    /**
     * searchActive - This function returns one page of active
     * listings matching a keyword in their title, category, location,
     * or description, plus an optional location fragment and
     * case-insensitive exact category. Optional min and max prices bound
     * the range inclusively.
     * Supplier is fetched so ListingResponse can read the owner after
     * the transaction ends.
     *
     * Parameters:
     * keyword - The already-escaped search fragment, or an empty string
     * location - The already-escaped location fragment, or empty
     * category - The exact category, or an empty string
     * hasMinPrice - Whether to apply the inclusive lower price
     * minPrice - The lower price, or zero when its filter is omitted
     * hasMaxPrice - Whether to apply the inclusive upper price
     * maxPrice - The upper price, or zero when its filter is omitted
     * pageable - The page number, size, and sort
     *
     * Return - One page of matching active listings
     */
    @Query(value = """
            SELECT listing FROM Listing listing
            JOIN FETCH listing.supplier
            WHERE listing.active = true
              AND (:keyword = ''
                   OR LOWER(listing.title) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.category) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.location) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.description) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\')
              AND (:location = ''
                   OR LOWER(listing.location) LIKE LOWER(
                           CONCAT('%', :location, '%')) ESCAPE '\\')
              AND (:category = ''
                   OR LOWER(listing.category) = LOWER(:category))
              AND (:hasMinPrice = false
                   OR listing.price >= :minPrice)
              AND (:hasMaxPrice = false
                   OR listing.price <= :maxPrice)
            """,
            countQuery = """
            SELECT COUNT(listing) FROM Listing listing
            WHERE listing.active = true
              AND (:keyword = ''
                   OR LOWER(listing.title) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.category) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.location) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
                   OR LOWER(listing.description) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\')
              AND (:location = ''
                   OR LOWER(listing.location) LIKE LOWER(
                           CONCAT('%', :location, '%')) ESCAPE '\\')
              AND (:category = ''
                   OR LOWER(listing.category) = LOWER(:category))
              AND (:hasMinPrice = false
                   OR listing.price >= :minPrice)
              AND (:hasMaxPrice = false
                   OR listing.price <= :maxPrice)
            """)
    Page<Listing> searchActive(@Param("keyword") String keyword,
            @Param("location") String location,
            @Param("category") String category,
            @Param("hasMinPrice") boolean hasMinPrice,
            @Param("minPrice") BigDecimal minPrice,
            @Param("hasMaxPrice") boolean hasMaxPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);
}

/**
 * This program proves LST-01 create, edit, and deactivate in the
 * service: the JWT AuthenticatedUser is the owner, a second supplier
 * is 403, and deactivate never deletes the row.
 *
 * File:   ListingServiceTest.java
 * Course: AUCSC 325
 */
package com.nicheflow.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import org.mockito.junit.jupiter.MockitoExtension;

import com.nicheflow.TestListings;
import com.nicheflow.TestUsers;
import com.nicheflow.exception.InvalidSearchException;
import com.nicheflow.exception.ListingAccessDeniedException;
import com.nicheflow.exception.ListingNotFoundException;
import com.nicheflow.model.Listing;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.ListingRepository;
import com.nicheflow.repository.ReviewRepository;
import com.nicheflow.repository.ReviewRepository.ListingRatingSummary;
import com.nicheflow.repository.UserRepository;
import com.nicheflow.security.AuthenticatedUser;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    private static final BigDecimal PRICE = new BigDecimal("25.00");
    private static final String LOCATION = "Edmonton";
    private static final String DESCRIPTION = "A day on the river.";

    private final User owner = TestUsers.withId(7L, "ada@example.com",
            "$2a$10$hashed", Role.SUPPLIER);
    private final AuthenticatedUser ownerCaller = new AuthenticatedUser(
            7L, "ada@example.com", Role.SUPPLIER);
    private final AuthenticatedUser otherSupplier = new AuthenticatedUser(
            8L, "other@example.com", Role.SUPPLIER);
    private final AuthenticatedUser customerCaller = new AuthenticatedUser(
            9L, "bob@example.com", Role.CUSTOMER);

    @Mock
    private ListingRepository listingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @InjectMocks
    private ListingService listingService;

    @Captor
    private ArgumentCaptor<Listing> savedListing;

    @Captor
    private ArgumentCaptor<Pageable> pageableCaptor;

    /**
     * createStoresTheJwtCallerAsTheSupplier - This function checks
     * that the saved listing's owner is the User loaded by the JWT
     * id, not a client-chosen supplier.
     */
    @Test
    void createStoresTheJwtCallerAsTheSupplier() {
        given(userRepository.findById(7L)).willReturn(Optional.of(owner));
        given(listingRepository.save(any(Listing.class)))
                .willAnswer(call -> call.getArgument(0));

        listingService.create(ownerCaller, "Kayak", "SPORTS", PRICE,
                LOCATION, DESCRIPTION, "Use the west entrance.");

        verify(listingRepository).save(savedListing.capture());
        assertThat(savedListing.getValue().getSupplier()).isSameAs(owner);
        assertThat(savedListing.getValue().getLocation()).isEqualTo(LOCATION);
        assertThat(savedListing.getValue().getDescription())
                .isEqualTo(DESCRIPTION);
        assertThat(savedListing.getValue().getAccessInstructions())
                .isEqualTo("Use the west entrance.");
        assertThat(savedListing.getValue().isActive()).isTrue();
    }

    /**
     * createRejectsACustomerCaller - This function proves a CUSTOMER
     * JWT cannot open a listing.
     */
    @Test
    void createRejectsACustomerCaller() {
        assertThatThrownBy(() -> listingService.create(customerCaller,
                "Kayak", "SPORTS", PRICE, LOCATION, DESCRIPTION, null))
                .isInstanceOf(ListingAccessDeniedException.class);

        verify(listingRepository, never()).save(any(Listing.class));
    }

    /**
     * updateChangesFieldsWhenTheJwtCallerOwnsTheListing - This
     * function edits title, category, and price for the owner.
     */
    @Test
    void updateChangesFieldsWhenTheJwtCallerOwnsTheListing() {
        Listing stored = TestListings.withId(3L, "Old", "OLD",
                new BigDecimal("10.00"), owner);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));
        given(listingRepository.save(any(Listing.class)))
                .willAnswer(call -> call.getArgument(0));

        Listing updated = listingService.update(ownerCaller, 3L,
                "New kayak", "WATER", PRICE, "Calgary",
                "An afternoon rental.", "Use the west entrance.");

        assertThat(updated.getTitle()).isEqualTo("New kayak");
        assertThat(updated.getCategory()).isEqualTo("WATER");
        assertThat(updated.getPrice()).isEqualByComparingTo(PRICE);
        assertThat(updated.getLocation()).isEqualTo("Calgary");
        assertThat(updated.getDescription())
                .isEqualTo("An afternoon rental.");
        assertThat(updated.getAccessInstructions())
                .isEqualTo("Use the west entrance.");
        assertThat(updated.getSupplier()).isSameAs(owner);
    }

    /**
     * updateRejectsADifferentSupplier - This function proves another
     * SUPPLIER JWT cannot edit Ada's listing.
     */
    @Test
    void updateRejectsADifferentSupplier() {
        Listing stored = TestListings.withId(3L, "Kayak", "SPORTS",
                PRICE, owner);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));

        assertThatThrownBy(() -> listingService.update(otherSupplier, 3L,
                "Stolen", "SPORTS", PRICE, LOCATION, DESCRIPTION, null))
                .isInstanceOf(ListingAccessDeniedException.class);

        verify(listingRepository, never()).save(any(Listing.class));
    }

    /**
     * deactivateSetsActiveFalseAndDoesNotDelete - This function hides
     * the listing and never calls delete.
     */
    @Test
    void deactivateSetsActiveFalseAndDoesNotDelete() {
        Listing stored = TestListings.withId(3L, "Kayak", "SPORTS",
                PRICE, owner);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));
        given(listingRepository.save(any(Listing.class)))
                .willAnswer(call -> call.getArgument(0));

        Listing hidden = listingService.deactivate(ownerCaller, 3L);

        assertThat(hidden.isActive()).isFalse();
        verify(listingRepository).save(stored);
        verify(listingRepository, never()).delete(any(Listing.class));
        verify(listingRepository, never()).deleteById(any());
    }

    @Test
    void reactivateSetsActiveTrueAndSavesTheOwnedListing() {
        Listing stored = TestListings.withId(3L, "Kayak", "SPORTS",
                PRICE, owner);
        stored.setActive(false);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));
        given(listingRepository.save(any(Listing.class)))
                .willAnswer(call -> call.getArgument(0));

        Listing reactivated = listingService.reactivate(ownerCaller, 3L);

        assertThat(reactivated.isActive()).isTrue();
        verify(listingRepository).save(stored);
    }

    @Test
    void reactivateRejectsADifferentSupplier() {
        Listing stored = TestListings.withId(3L, "Kayak", "SPORTS",
                PRICE, owner);
        stored.setActive(false);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));

        assertThatThrownBy(() -> listingService.reactivate(otherSupplier, 3L))
                .isInstanceOf(ListingAccessDeniedException.class);

        verify(listingRepository, never()).save(any(Listing.class));
    }

    /**
     * deactivateRejectsADifferentSupplier - This function proves
     * another SUPPLIER JWT cannot hide Ada's listing.
     */
    @Test
    void deactivateRejectsADifferentSupplier() {
        Listing stored = TestListings.withId(3L, "Kayak", "SPORTS",
                PRICE, owner);
        given(listingRepository.findById(3L))
                .willReturn(Optional.of(stored));

        assertThatThrownBy(() -> listingService.deactivate(otherSupplier,
                3L))
                .isInstanceOf(ListingAccessDeniedException.class);

        verify(listingRepository, never()).save(any(Listing.class));
        verify(listingRepository, never()).deleteById(any());
    }

    /**
     * updateRejectsAMissingListing - This function proves an unknown
     * id is 404, not a silent create.
     */
    @Test
    void updateRejectsAMissingListing() {
        given(listingRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> listingService.update(ownerCaller, 99L,
                "Kayak", "SPORTS", PRICE, LOCATION, DESCRIPTION, null))
                .isInstanceOf(ListingNotFoundException.class);
    }

    /**
     * searchTreatsBlankFiltersAsUnset - This function sends blank
     * keyword and category so the query runs without those filters.
     */
    @Test
    void searchTreatsBlankFiltersAsUnset() {
        given(listingRepository.searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        assertThat(listingService.search("   ", "", null, null, null,
                null).getContent()).isEmpty();

        verify(listingRepository).searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                any(Pageable.class));
    }

    /**
     * searchEscapesLikeWildcardsInTheKeyword - This function proves
     * a % in the keyword is escaped so it is not a LIKE wildcard.
     */
    @Test
    void searchEscapesLikeWildcardsInTheKeyword() {
        given(listingRepository.searchActive(eq("100\\%"), eq(""), eq(""),
                eq(false), eq(BigDecimal.ZERO), eq(false),
                eq(BigDecimal.ZERO), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search("100%", null, null, null, null, null);

        verify(listingRepository).searchActive(eq("100\\%"), eq(""), eq(""),
                eq(false), eq(BigDecimal.ZERO), eq(false),
                eq(BigDecimal.ZERO), any(Pageable.class));
    }

    /**
     * searchPassesTrimmedExactCategory - This function trims the
     * category and leaves its case alone for the exact match.
     */
    @Test
    void searchPassesTrimmedExactCategory() {
        given(listingRepository.searchActive(eq(""), eq(""), eq("SPORTS"),
                eq(false), eq(BigDecimal.ZERO), eq(false),
                eq(BigDecimal.ZERO), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search(null, "  SPORTS  ", null, null, null,
                null);

        verify(listingRepository).searchActive(eq(""), eq(""), eq("SPORTS"),
                eq(false), eq(BigDecimal.ZERO), eq(false),
                eq(BigDecimal.ZERO), any(Pageable.class));
    }

    /**
     * searchPassesInclusivePriceBounds - This function forwards
     * minPrice and maxPrice unchanged to the query.
     */
    @Test
    void searchPassesInclusivePriceBounds() {
        BigDecimal minPrice = new BigDecimal("10.00");
        BigDecimal maxPrice = new BigDecimal("50.00");
        given(listingRepository.searchActive(eq(""), eq(""), eq(""), eq(true),
                eq(minPrice), eq(true), eq(maxPrice),
                any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search(null, null, minPrice, maxPrice, null,
                null);

        verify(listingRepository).searchActive(eq(""), eq(""), eq(""), eq(true),
                eq(minPrice), eq(true), eq(maxPrice),
                any(Pageable.class));
    }

    @Test
    void searchEscapesLocationAndAppliesRequestedSort() {
        given(listingRepository.searchActive(eq("kayak"), eq("calgary\\%"),
                eq(""), eq(false), eq(BigDecimal.ZERO), eq(false),
                eq(BigDecimal.ZERO), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search("kayak", " calgary% ", null, null, null,
                2, 10, "price-descending");

        verify(listingRepository).searchActive(eq("kayak"),
                eq("calgary\\%"), eq(""), eq(false), eq(BigDecimal.ZERO),
                eq(false), eq(BigDecimal.ZERO), pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().getOrderFor("price").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    /**
     * searchRejectsMinPriceGreaterThanMaxPrice - This function
     * proves an inverted range is 400, not an empty page.
     */
    @Test
    void searchRejectsMinPriceGreaterThanMaxPrice() {
        assertThatThrownBy(() -> listingService.search(null, null,
                new BigDecimal("50.00"), new BigDecimal("10.00"),
                null, null))
                .isInstanceOf(InvalidSearchException.class);

        verify(listingRepository, never()).searchActive(any(), any(), any(),
                anyBoolean(), any(), anyBoolean(), any(), any());
    }

    /**
     * searchUsesDefaultPageAndSize - This function proves omitted
     * page and size become page 0 and size 20, sorted by id.
     */
    @Test
    void searchUsesDefaultPageAndSize() {
        given(listingRepository.searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search(null, null, null, null, null, null);

        verify(listingRepository).searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    /**
     * searchCapsPageSizeAndClampsANegativePage - This function
     * covers pagination boundaries: size 1000 becomes 100, page
     * -1 becomes 0.
     */
    @Test
    void searchCapsPageSizeAndClampsANegativePage() {
        given(listingRepository.searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        listingService.search(null, null, null, null, -1, 1000);

        verify(listingRepository).searchActive(eq(""), eq(""), eq(""), eq(false),
                eq(BigDecimal.ZERO), eq(false), eq(BigDecimal.ZERO),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize())
                .isEqualTo(100);
    }

    /**
     * findActiveReturnsAnActiveListing - This function checks one
     * active listing loads by id.
     */
    @Test
    void findActiveReturnsAnActiveListing() {
        Listing listing = TestListings.withId(21L, "Kayak", "SPORTS",
                PRICE, owner);
        given(listingRepository.findActiveById(21L))
                .willReturn(Optional.of(listing));

        assertThat(listingService.findActive(21L)).isSameAs(listing);
    }

    /**
     * findActiveRejectsAMissingOrHiddenListing - This function checks a
     * missing or deactivated listing is reported as not found.
     */
    @Test
    void findActiveRejectsAMissingOrHiddenListing() {
        given(listingRepository.findActiveById(99L))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> listingService.findActive(99L))
                .isInstanceOf(ListingNotFoundException.class);
    }

    /**
     * ratingSummariesAveragesAcrossReviewsForAListing - This function
     * proves the summary map is keyed by listing id.
     */
    @Test
    void ratingSummariesAveragesAcrossReviewsForAListing() {
        ListingRatingSummary summary = new ListingRatingSummary() {
            @Override
            public Long getListingId() {
                return 3L;
            }

            @Override
            public Double getAverageRating() {
                return 4.5;
            }

            @Override
            public Long getReviewCount() {
                return 2L;
            }
        };
        given(reviewRepository.summarizeByListingIds(List.of(3L)))
                .willReturn(List.of(summary));

        assertThat(listingService.ratingSummaries(List.of(3L)))
                .containsOnlyKeys(3L);
        assertThat(listingService.ratingSummaries(List.of(3L)).get(3L)
                .getAverageRating()).isEqualTo(4.5);
    }

    /**
     * ratingSummariesSkipsTheQueryForNoListings - This function
     * proves an empty id list never reaches the repository.
     */
    @Test
    void ratingSummariesSkipsTheQueryForNoListings() {
        assertThat(listingService.ratingSummaries(List.of())).isEmpty();

        verify(reviewRepository, never()).summarizeByListingIds(any());
    }
}

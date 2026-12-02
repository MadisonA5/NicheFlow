/**
 * This program is the black-box test suite for the BK-02 booking state
 * machine (pending, accepted, confirmed, completed, cancelled), who may
 * make each move, the BK-04 refund through the real cancel endpoint,
 * the access instructions endpoint, and the availability endpoint.
 * Every test goes through the HTTP API with real JWTs against a real
 * PostgreSQL (Testcontainers). Each test makes its own users and
 * listing. Needs Docker.
 *
 * File:   BookingLifecycleBlackBoxTest.java
 */
package com.nicheflow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BookingLifecycleBlackBoxTest {

    private static final String PASSWORD = "correct-horse";
    private static final long MISSING_ID = 999_999_999L;
    private static final String T10 = "2031-05-01T10:00:00Z";
    private static final String T11 = "2031-05-01T11:00:00Z";

    @Autowired
    private MockMvc mockMvc;

    /** One booking and the people around it. */
    private record Ctx(String supplier, String customer, long listingId,
            long bookingId) {
    }

    // =================================================================
    // STATE MACHINE: every (state, action) pair
    // Parties: the listing supplier accepts and completes; the booking
    // customer confirms and cancels.
    // =================================================================

    /**
     * Allowed moves: pending to accepted, confirmed or cancelled;
     * accepted to confirmed or cancelled; confirmed to completed or
     * cancelled. Everything else is rejected (4xx).
     * NOTE: the README says pending goes to accepted before confirmed,
     * but the code lets a customer confirm a pending booking directly.
     * The PENDING,confirm row records what the code does today.
     */
    @ParameterizedTest(name = "{0} + {1} -> allowed={2}")
    @CsvSource({
            "PENDING,accept,true",
            "PENDING,confirm,true",
            "PENDING,complete,false",
            "PENDING,cancel,true",
            "ACCEPTED,accept,false",
            "ACCEPTED,confirm,true",
            "ACCEPTED,complete,false",
            "ACCEPTED,cancel,true",
            "CONFIRMED,accept,false",
            "CONFIRMED,confirm,false",
            "CONFIRMED,complete,true",
            "CONFIRMED,cancel,true",
            "COMPLETED,accept,false",
            "COMPLETED,confirm,false",
            "COMPLETED,complete,false",
            "COMPLETED,cancel,false",
            "CANCELLED,accept,false",
            "CANCELLED,confirm,false",
            "CANCELLED,complete,false",
            "CANCELLED,cancel,false"
    })
    void everyStateAndActionPair(String state, String action,
            boolean allowed) throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, state);
        String actor = action.equals("confirm") || action.equals("cancel")
                ? c.customer() : c.supplier();

        ResultActions result = act(actor, c.bookingId(), action);

        if (allowed) {
            result.andExpect(status().isOk())
                    .andExpect(jsonPath("$.status")
                            .value(resultingStatus(action)));
        } else {
            result.andExpect(status().is4xxClientError());
        }
    }

    // =================================================================
    // WHO MAY MAKE EACH MOVE (wrong party is 403)
    // =================================================================

    /** A customer cannot accept a request (supplier-only). */
    @Test
    void customerCannotAccept() throws Exception {
        Ctx c = newBooking(T10, T11);
        act(c.customer(), c.bookingId(), "accept")
                .andExpect(status().isForbidden());
    }

    /** A supplier who does not own the listing cannot accept. */
    @Test
    void otherSupplierCannotAccept() throws Exception {
        Ctx c = newBooking(T10, T11);
        act(login("SUPPLIER"), c.bookingId(), "accept")
                .andExpect(status().isForbidden());
    }

    /** A supplier cannot confirm and pay (customer-only). */
    @Test
    void supplierCannotConfirm() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "ACCEPTED");
        act(c.supplier(), c.bookingId(), "confirm")
                .andExpect(status().isForbidden());
    }

    /** A different customer cannot confirm someone else's booking. */
    @Test
    void otherCustomerCannotConfirm() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "ACCEPTED");
        act(login("CUSTOMER"), c.bookingId(), "confirm")
                .andExpect(status().isForbidden());
    }

    /** The booking's customer cannot mark it completed. */
    @Test
    void customerCannotComplete() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "CONFIRMED");
        act(c.customer(), c.bookingId(), "complete")
                .andExpect(status().isForbidden());
    }

    /** A supplier who does not own the listing cannot complete it. */
    @Test
    void otherSupplierCannotComplete() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "CONFIRMED");
        act(login("SUPPLIER"), c.bookingId(), "complete")
                .andExpect(status().isForbidden());
    }

    /** Unknown booking ids are 404; id 0 breaks the minimum (400). */
    @ParameterizedTest(name = "{0} on a missing booking")
    @CsvSource({"accept", "confirm", "complete", "cancel"})
    void missingAndInvalidBookingIds(String action) throws Exception {
        String actor = action.equals("confirm") || action.equals("cancel")
                ? login("CUSTOMER") : login("SUPPLIER");

        act(actor, MISSING_ID, action).andExpect(status().isNotFound());
        act(actor, 0, action).andExpect(status().isBadRequest());
    }

    // =================================================================
    // REFUND through the real cancel endpoint (BK-04)
    // full price 24 hours or more ahead, half later but before the
    // start, zero once started. Totals are compared with each other,
    // so these tests do not depend on how the price is calculated.
    // =================================================================

    @Test
    void refundDependsOnHowEarlyYouCancel() throws Exception {
        Instant now = Instant.now();
        BigDecimal full = cancelAndReadRefund(
                now.plus(48, ChronoUnit.HOURS),
                now.plus(72, ChronoUnit.HOURS));
        BigDecimal half = cancelAndReadRefund(
                now.plus(12, ChronoUnit.HOURS),
                now.plus(36, ChronoUnit.HOURS));
        BigDecimal none = cancelAndReadRefund(
                now.minus(2, ChronoUnit.HOURS),
                now.plus(22, ChronoUnit.HOURS));

        assertTrue(full.signum() > 0, "full refund should be above zero");
        assertEquals(0, half.compareTo(full.multiply(new BigDecimal("0.50"))
                .setScale(2, RoundingMode.HALF_UP)),
                "half refund was " + half + " but full was " + full);
        assertEquals(0, none.signum(),
                "refund after the start was " + none);
    }

    /** Before cancelling, the refund field is empty (null). */
    @Test
    void refundIsEmptyUntilCancelled() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "ACCEPTED");

        act(c.customer(), c.bookingId(), "confirm")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refundAmount").isEmpty());
    }

    // =================================================================
    // ACCESS INSTRUCTIONS: only the booking's customer, once confirmed
    // =================================================================

    /** The customer can read them once the booking is confirmed. */
    @Test
    void customerReadsInstructionsWhenConfirmed() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "CONFIRMED");

        instructions(c.customer(), c.bookingId())
                .andExpect(status().isOk());
    }

    /** Still readable after the booking is completed. */
    @Test
    void customerReadsInstructionsWhenCompleted() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "COMPLETED");

        instructions(c.customer(), c.bookingId())
                .andExpect(status().isOk());
    }

    /** Pending or accepted bookings do not reveal them (400). */
    @ParameterizedTest(name = "instructions while {0}")
    @CsvSource({"PENDING", "ACCEPTED", "CANCELLED"})
    void instructionsAreHiddenBeforeConfirmation(String state)
            throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, state);

        instructions(c.customer(), c.bookingId())
                .andExpect(status().isBadRequest());
    }

    /** Another customer and the supplier are both refused (403). */
    @Test
    void onlyTheBookingCustomerSeesInstructions() throws Exception {
        Ctx c = newBooking(T10, T11);
        driveTo(c, "CONFIRMED");

        instructions(login("CUSTOMER"), c.bookingId())
                .andExpect(status().isForbidden());
        instructions(c.supplier(), c.bookingId())
                .andExpect(status().isForbidden());
    }

    // =================================================================
    // AVAILABILITY: public list of reserved windows for a listing
    // =================================================================

    /** A new listing has no reserved windows, and no login is needed. */
    @Test
    void newListingHasNoReservedWindows() throws Exception {
        long listingId = createListing(login("SUPPLIER"));

        mockMvc.perform(get("/api/bookings/availability/" + listingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    /** A pending booking reserves its window; cancelling frees it. */
    @Test
    void bookingReservesAndCancelFreesTheWindow() throws Exception {
        Ctx c = newBooking(T10, T11);

        mockMvc.perform(get("/api/bookings/availability/" + c.listingId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        act(c.customer(), c.bookingId(), "cancel")
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/availability/" + c.listingId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    /** Boundary: listing id 0 breaks the minimum of 1 (400). */
    @Test
    void availabilityForListingIdZeroIsRejected() throws Exception {
        mockMvc.perform(get("/api/bookings/availability/0"))
                .andExpect(status().isBadRequest());
    }

    // =================================================================
    // HELPERS
    // =================================================================

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String resultingStatus(String action) {
        return switch (action) {
            case "accept" -> "ACCEPTED";
            case "confirm" -> "CONFIRMED";
            case "complete" -> "COMPLETED";
            case "cancel" -> "CANCELLED";
            default -> throw new IllegalArgumentException(action);
        };
    }

    /** Moves a fresh pending booking to the state, using the real API. */
    private void driveTo(Ctx c, String state) throws Exception {
        switch (state) {
            case "PENDING" -> { }
            case "ACCEPTED" -> act(c.supplier(), c.bookingId(), "accept")
                    .andExpect(status().isOk());
            case "CONFIRMED" -> {
                act(c.supplier(), c.bookingId(), "accept")
                        .andExpect(status().isOk());
                act(c.customer(), c.bookingId(), "confirm")
                        .andExpect(status().isOk());
            }
            case "COMPLETED" -> {
                act(c.supplier(), c.bookingId(), "accept")
                        .andExpect(status().isOk());
                act(c.customer(), c.bookingId(), "confirm")
                        .andExpect(status().isOk());
                act(c.supplier(), c.bookingId(), "complete")
                        .andExpect(status().isOk());
            }
            case "CANCELLED" -> act(c.customer(), c.bookingId(), "cancel")
                    .andExpect(status().isOk());
            default -> throw new IllegalArgumentException(state);
        }
    }

    private ResultActions act(String token, long bookingId, String action)
            throws Exception {
        return mockMvc.perform(put("/api/bookings/" + bookingId + "/"
                + action)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions instructions(String token, long bookingId)
            throws Exception {
        return mockMvc.perform(get("/api/bookings/" + bookingId
                + "/access-instructions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    /** Books a fresh 1-listing, 1-booking setup and cancels it. */
    private BigDecimal cancelAndReadRefund(Instant start, Instant end)
            throws Exception {
        Ctx c = newBooking(start.toString(), end.toString());
        MvcResult result = act(c.customer(), c.bookingId(), "cancel")
                .andExpect(status().isOk())
                .andReturn();
        Object refund = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.refundAmount");
        return new BigDecimal(String.valueOf(refund));
    }

    /** New supplier, listing and customer; the customer books a window. */
    private Ctx newBooking(String start, String end) throws Exception {
        String supplier = login("SUPPLIER");
        long listingId = createListing(supplier);
        String customer = login("CUSTOMER");
        MvcResult booking = mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"listingId":%d,"startTime":"%s","endTime":"%s"}
                        """.formatted(listingId, start, end)))
                .andExpect(status().isCreated())
                .andReturn();
        Number bookingId = JsonPath.read(
                booking.getResponse().getContentAsString(), "$.id");
        return new Ctx(supplier, customer, listingId,
                bookingId.longValue());
    }

    private long createListing(String supplierToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                .header(HttpHeaders.AUTHORIZATION, bearer(supplierToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"Kayak %s","category":"SPORTS","price":50.00,"location":"Camrose","description":"Test listing"}
                        """.formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    /** Registers a fresh user with the role and returns their JWT. */
    private String login(String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID()
                + "@example.com";
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","role":"%s"}
                        """.formatted(email, PASSWORD, role)))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(login.getResponse().getContentAsString(),
                "$.token");
    }
}

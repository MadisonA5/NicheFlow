/**
 * This program proves the BK-01 HTTP surface uses the same JWT
 * AuthenticatedUser as listing writes: a customer create returns the
 * pending booking, a supplier is 403, and an overlap is 409. An
 * admin cancel is the HTTP proof that ADMIN may cancel another
 * user's booking.
 *
 * File:   BookingControllerTest.java
 * Course: AUCSC 325
 *
 */
package com.nicheflow.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nicheflow.TestBookings;
import com.nicheflow.TestListings;
import com.nicheflow.TestUsers;
import com.nicheflow.config.SecurityConfig;
import com.nicheflow.dto.BookingAvailabilityResponse;
import com.nicheflow.exception.BookingAccessDeniedException;
import com.nicheflow.exception.BookingConflictException;
import com.nicheflow.exception.GlobalExceptionHandler;
import com.nicheflow.exception.InvalidBookingException;
import com.nicheflow.exception.ListingNotFoundException;
import com.nicheflow.model.Booking;
import com.nicheflow.model.BookingStatus;
import com.nicheflow.model.Listing;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.security.AuthenticatedUser;
import com.nicheflow.service.BookingService;
import com.nicheflow.service.JwtService;

@WebMvcTest(BookingController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class })
class BookingControllerTest {

    private static final Instant START = Instant.parse(
            "2026-11-01T15:00:00Z");
    private static final Instant END = Instant.parse(
            "2026-11-01T16:00:00Z");
    private static final String CREATE_BODY = """
            {
              "listingId": 3,
              "startTime": "2026-11-01T15:00:00Z",
              "endTime": "2026-11-01T16:00:00Z"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void availabilityIsPublicAndReturnsOnlyDateRanges() throws Exception {
        given(bookingService.getUnavailablePeriods(3L))
                .willReturn(List.of(
                        new BookingAvailabilityResponse(START, END)));

        mockMvc.perform(get("/api/bookings/availability/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].startTime")
                        .value("2026-11-01T15:00:00Z"))
                .andExpect(jsonPath("$[0].endTime")
                        .value("2026-11-01T16:00:00Z"))
                .andExpect(jsonPath("$[0].customerId").doesNotExist());

        verify(bookingService).getUnavailablePeriods(3L);
    }

    /**
     * createPassesTheJwtPrincipalIntoTheService - This function
     * stubs jwtService.parse and checks BookingService.create
     * receives that customer, then returns a pending booking.
     */
    @Test
    void createPassesTheJwtPrincipalIntoTheService() throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        given(bookingService.create(eq(caller), eq(3L), eq(START),
                eq(END))).willReturn(pendingBooking());

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.listingId").value(3))
                .andExpect(jsonPath("$.customerId").value(9))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.startTime")
                        .value("2026-11-01T15:00:00Z"))
                .andExpect(jsonPath("$.endTime")
                        .value("2026-11-01T16:00:00Z"));

        verify(bookingService).create(eq(caller), eq(3L), eq(START),
                eq(END));
    }

    /**
     * createWithoutATokenReturns401 - This function hits create with
     * no Authorization header.
     */
    @Test
    void createWithoutATokenReturns401() throws Exception {
        mockMvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_BODY))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).create(any(), any(), any(),
                any());
    }

    /**
     * createWithASupplierTokenReturns403 - This function sends a
     * SUPPLIER JWT and expects the ROLE_CUSTOMER gate.
     */
    @Test
    void createWithASupplierTokenReturns403() throws Exception {
        given(jwtService.parse("supplier-token"))
                .willReturn(new AuthenticatedUser(7L, "ada@example.com",
                        Role.SUPPLIER));

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer supplier-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_BODY))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).create(any(), any(), any(),
                any());
    }

    /**
     * createWhenTheWindowOverlapsReturns409 - This function stubs the
     * exclusion-constraint failure so the client gets a conflict.
     */
    @Test
    void createWhenTheWindowOverlapsReturns409() throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        given(bookingService.create(eq(caller), eq(3L), eq(START),
                eq(END))).willThrow(new BookingConflictException());

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Booking conflict"));
    }

    /**
     * createWhenTheListingIsMissingReturns404 - This function stubs a
     * missing listing id so the client gets 404.
     */
    @Test
    void createWhenTheListingIsMissingReturns404() throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        given(bookingService.create(eq(caller), eq(99L), eq(START),
                eq(END))).willThrow(new ListingNotFoundException(99L));

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "listingId": 99,
                          "startTime": "2026-11-01T15:00:00Z",
                          "endTime": "2026-11-01T16:00:00Z"
                        }
                        """))
                .andExpect(status().isNotFound());
    }

    /**
     * createWhenTheWindowIsInvalidReturns400 - This function stubs a
     * window the service rejected.
     */
    @Test
    void createWhenTheWindowIsInvalidReturns400() throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        given(bookingService.create(eq(caller), eq(3L), eq(START),
                eq(START))).willThrow(new InvalidBookingException(
                        "endTime must be after startTime"));

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "listingId": 3,
                          "startTime": "2026-11-01T15:00:00Z",
                          "endTime": "2026-11-01T15:00:00Z"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("endTime must be after startTime"));
    }

    /**
     * createWithAMissingEndTimeReturns400 - This function omits
     * endTime so bean validation rejects the body.
     */
    @Test
    void createWithAMissingEndTimeReturns400() throws Exception {
        customer(9L, "good-token");

        mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"listingId":3,"startTime":"2026-11-01T15:00:00Z"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.endTime").exists());

        verify(bookingService, never()).create(any(), any(), any(),
                any());
    }

    /**
     * confirmPassesTheJwtPrincipalIntoTheService - This function
     * checks confirm receives the customer from the JWT and returns
     * the booking as confirmed.
     */
    @Test
    void confirmPassesTheJwtPrincipalIntoTheService() throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        Booking confirmed = pendingBooking();
        confirmed.setStatus(BookingStatus.CONFIRMED);
        given(bookingService.confirm(caller, 11L)).willReturn(confirmed);

        mockMvc.perform(put("/api/bookings/11/confirm")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.customerId").value(9));

        verify(bookingService).confirm(caller, 11L);
    }

    /**
     * confirmWithoutATokenReturns401 - This function hits confirm
     * with no Authorization header.
     */
    @Test
    void confirmWithoutATokenReturns401() throws Exception {
        mockMvc.perform(put("/api/bookings/11/confirm"))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).confirm(any(), any());
    }

    /**
     * confirmWithASupplierTokenReturns403 - This function sends a
     * SUPPLIER JWT and expects the ROLE_CUSTOMER gate.
     */
    @Test
    void confirmWithASupplierTokenReturns403() throws Exception {
        given(jwtService.parse("supplier-token"))
                .willReturn(new AuthenticatedUser(7L, "ada@example.com",
                        Role.SUPPLIER));

        mockMvc.perform(put("/api/bookings/11/confirm")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer supplier-token"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).confirm(any(), any());
    }

    @Test
    void supplierCanAcceptBookingRequest() throws Exception {
        AuthenticatedUser supplier = new AuthenticatedUser(7L,
                "ada@example.com", Role.SUPPLIER);
        given(jwtService.parse("supplier-token")).willReturn(supplier);
        Booking accepted = pendingBooking();
        accepted.setStatus(BookingStatus.ACCEPTED);
        given(bookingService.accept(supplier, 11L)).willReturn(accepted);

        mockMvc.perform(put("/api/bookings/11/accept")
                .header(HttpHeaders.AUTHORIZATION, "Bearer supplier-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        verify(bookingService).accept(supplier, 11L);
    }

    @Test
    void acceptingBookingRequiresSupplierRole() throws Exception {
        customer(9L, "customer-token");

        mockMvc.perform(put("/api/bookings/11/accept")
                .header(HttpHeaders.AUTHORIZATION, "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).accept(any(), any());
    }

    @Test
    void acceptingBookingRequiresAuthentication() throws Exception {
        mockMvc.perform(put("/api/bookings/11/accept"))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).accept(any(), any());
    }

    @Test
    void supplierCanDeclineBookingRequest() throws Exception {
        AuthenticatedUser supplier = new AuthenticatedUser(7L,
                "ada@example.com", Role.SUPPLIER);
        given(jwtService.parse("supplier-token")).willReturn(supplier);
        Booking declined = pendingBooking();
        declined.setStatus(BookingStatus.DECLINED);
        given(bookingService.decline(supplier, 11L)).willReturn(declined);

        mockMvc.perform(put("/api/bookings/11/decline")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer supplier-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("DECLINED"));

        verify(bookingService).decline(supplier, 11L);
    }

    @Test
    void decliningBookingRequiresSupplierRole() throws Exception {
        customer(9L, "customer-token");

        mockMvc.perform(put("/api/bookings/11/decline")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).decline(any(), any());
    }

    @Test
    void decliningBookingRequiresAuthentication() throws Exception {
        mockMvc.perform(put("/api/bookings/11/decline"))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).decline(any(), any());
    }

    @Test
    void supplierCanCompleteAConfirmedBooking() throws Exception {
        AuthenticatedUser supplier = new AuthenticatedUser(7L,
                "ada@example.com", Role.SUPPLIER);
        given(jwtService.parse("supplier-token")).willReturn(supplier);
        Booking completed = pendingBooking();
        completed.setStatus(BookingStatus.COMPLETED);
        given(bookingService.complete(supplier, 11L))
                .willReturn(completed);

        mockMvc.perform(put("/api/bookings/11/complete")
                .header(HttpHeaders.AUTHORIZATION, "Bearer supplier-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(bookingService).complete(supplier, 11L);
    }

    @Test
    void completingBookingRequiresSupplierRole() throws Exception {
        customer(9L, "customer-token");

        mockMvc.perform(put("/api/bookings/11/complete")
                .header(HttpHeaders.AUTHORIZATION, "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).complete(any(), any());
    }

    @Test
    void completingBookingRequiresAuthentication() throws Exception {
        mockMvc.perform(put("/api/bookings/11/complete"))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).complete(any(), any());
    }

    /**
     * confirmWhenTheServiceDeniesTheCallerReturns403 - This function
     * stubs another customer so the ownership check is 403.
     */
    @Test
    void confirmWhenTheServiceDeniesTheCallerReturns403() throws Exception {
        AuthenticatedUser other = customer(8L, "other-token");
        given(bookingService.confirm(other, 11L)).willThrow(
                new BookingAccessDeniedException(
                        "You are not allowed to change this booking"));

        mockMvc.perform(put("/api/bookings/11/confirm")
                .header(HttpHeaders.AUTHORIZATION, "Bearer other-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title")
                        .value("Booking access denied"));
    }

    /**
     * cancelPassesTheJwtPrincipalAndReturnsTheRefund - This function
     * checks cancel receives the customer from the JWT and returns
     * the refund in the JSON body.
     */
    @Test
    void cancelPassesTheJwtPrincipalAndReturnsTheRefund()
            throws Exception {
        AuthenticatedUser caller = customer(9L, "good-token");
        Booking cancelled = pendingBooking();
        cancelled.setStatus(BookingStatus.CANCELLED);
        cancelled.setRefundAmount(new BigDecimal("25.00"));
        given(bookingService.cancel(caller, 11L)).willReturn(cancelled);

        mockMvc.perform(put("/api/bookings/11/cancel")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundAmount").value(25.00));

        verify(bookingService).cancel(caller, 11L);
    }

    /**
     * cancelWithoutATokenReturns401 - This function hits cancel with
     * no Authorization header.
     */
    @Test
    void cancelWithoutATokenReturns401() throws Exception {
        mockMvc.perform(put("/api/bookings/11/cancel"))
                .andExpect(status().isUnauthorized());

        verify(bookingService, never()).cancel(any(), any());
    }

    /**
     * cancelWhenTheServiceDeniesTheCallerReturns403 - This function
     * stubs another customer so the party check is 403.
     */
    @Test
    void cancelWhenTheServiceDeniesTheCallerReturns403() throws Exception {
        AuthenticatedUser other = customer(8L, "other-token");
        given(bookingService.cancel(other, 11L)).willThrow(
                new BookingAccessDeniedException(
                        "You are not allowed to change this booking"));

        mockMvc.perform(put("/api/bookings/11/cancel")
                .header(HttpHeaders.AUTHORIZATION, "Bearer other-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title")
                        .value("Booking access denied"));
    }

    /**
     * cancelWithAnAdminTokenReturnsTheRefund - This function sends
     * an ADMIN JWT for a booking owned by another user. The filter
     * lets ADMIN through, and the body carries the refund.
     */
    @Test
    void cancelWithAnAdminTokenReturnsTheRefund() throws Exception {
        AuthenticatedUser admin = new AuthenticatedUser(4L,
                "admin@example.com", Role.ADMIN);
        given(jwtService.parse("admin-token")).willReturn(admin);
        Booking cancelled = pendingBooking();
        cancelled.setStatus(BookingStatus.CANCELLED);
        cancelled.setRefundAmount(new BigDecimal("25.00"));
        given(bookingService.cancel(admin, 11L)).willReturn(cancelled);

        mockMvc.perform(put("/api/bookings/11/cancel")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.customerId").value(9))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundAmount").value(25.00));

        verify(bookingService).cancel(admin, 11L);
    }

    /**
     * customer - This function stubs jwtService.parse so the filter
     * places a CUSTOMER AuthenticatedUser in the security context.
     *
     * Parameters:
     * id - The JWT subject / user id
     * token - The fake compact JWT on the Authorization header
     *
     * Return - The principal the filter will inject
     */
    private AuthenticatedUser customer(long id, String token) {
        AuthenticatedUser caller = new AuthenticatedUser(id,
                "bob@example.com", Role.CUSTOMER);
        given(jwtService.parse(token)).willReturn(caller);
        return caller;
    }

    /**
     * pendingBooking - This function builds the booking the service
     * stub returns after a successful create.
     *
     * Return - A pending booking with id 11
     */
    private static Booking pendingBooking() {
        User customer = TestUsers.withId(9L, "bob@example.com",
                "$2a$10$hashed", Role.CUSTOMER);
        User supplier = TestUsers.withId(7L, "ada@example.com",
                "$2a$10$hashed", Role.SUPPLIER);
        Listing listing = TestListings.withId(3L, "Kayak", "SPORTS",
                new BigDecimal("25.00"), supplier);

        return TestBookings.withId(11L, listing, customer, START, END);
    }
}

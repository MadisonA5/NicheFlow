package com.nicheflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.nicheflow.TestListings;
import com.nicheflow.TestUsers;
import com.nicheflow.model.Listing;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.ListingRepository;
import com.nicheflow.repository.PasswordResetTokenRepository;
import com.nicheflow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ListingRepository listingRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    private AdminService service;

    @BeforeEach
    void setUp() {
        service = new AdminService(userRepository, listingRepository,
                passwordResetTokenRepository);
    }

    @Test
    void deletingCustomerAnonymizesAccountAndInvalidatesResetTokens() {
        User customer = TestUsers.withId(9L, "bob@example.com", "$2a$hash",
                Role.CUSTOMER);
        given(userRepository.findById(9L)).willReturn(Optional.of(customer));

        service.deleteUser(9L);

        assertThat(customer.isDeleted()).isTrue();
        assertThat(customer.getName()).isEqualTo("Deleted user");
        assertThat(customer.getEmail())
                .isEqualTo("deleted-9@deleted.nicheflow.invalid");
        assertThat(customer.getPasswordHash()).isNotEqualTo("$2a$hash");
        verify(passwordResetTokenRepository).deleteForUserId(9L);
        verify(userRepository).save(customer);
        verify(listingRepository, never()).findAllBySupplierId(9L);
    }

    @Test
    void deletingSupplierDeactivatesEveryListing() {
        User supplier = TestUsers.withId(12L, "supplier@example.com",
                "$2a$hash", Role.SUPPLIER);
        Listing first = TestListings.withId(3L, "Kayak", "SPORTS",
                new BigDecimal("25.00"), supplier);
        Listing second = TestListings.withId(4L, "Tent", "OUTDOORS",
                new BigDecimal("15.00"), supplier);
        given(userRepository.findById(12L)).willReturn(Optional.of(supplier));
        given(listingRepository.findAllBySupplierId(12L))
                .willReturn(List.of(first, second));

        service.deleteUser(12L);

        assertThat(first.isActive()).isFalse();
        assertThat(second.isActive()).isFalse();
        assertThat(supplier.isDeleted()).isTrue();
    }

    @Test
    void deletingAdminIsRejectedWithoutChangingAccount() {
        User admin = TestUsers.withId(1L, "admin@example.com", "$2a$hash",
                Role.ADMIN);
        given(userRepository.findById(1L)).willReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.deleteUser(1L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);

        assertThat(admin.isDeleted()).isFalse();
        verify(userRepository, never()).save(admin);
        verify(passwordResetTokenRepository, never()).deleteForUserId(1L);
    }

    @Test
    void deletingMissingAccountReturnsNotFound() {
        given(userRepository.findById(404L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteUser(404L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);
    }
}

package com.nicheflow.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.ListingRepository;
import com.nicheflow.repository.PasswordResetTokenRepository;
import com.nicheflow.repository.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    public AdminService(UserRepository userRepository,
            ListingRepository listingRepository,
            PasswordResetTokenRepository passwordResetTokenRepository) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
    }

    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .filter(account -> !account.isDeleted())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Account not found"));

        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Admin accounts cannot be deleted");
        }

        if (user.getRole() == Role.SUPPLIER) {
            listingRepository.findAllBySupplierId(userId)
                    .forEach(listing -> listing.setActive(false));
        }

        passwordResetTokenRepository.deleteForUserId(userId);
        user.anonymize();
        userRepository.save(user);
    }
}

package com.nicheflow.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nicheflow.exception.InvalidPasswordResetTokenException;
import com.nicheflow.exception.PasswordResetUnavailableException;
import com.nicheflow.model.PasswordResetToken;
import com.nicheflow.model.User;
import com.nicheflow.repository.PasswordResetTokenRepository;
import com.nicheflow.repository.UserRepository;

@Service
public class PasswordResetService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);
    private static final int TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final SecureRandom secureRandom;
    private final String mailHost;
    private final String mailFrom;
    private final String frontendUrl;

    public PasswordResetService(UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${nicheflow.mail.from:}") String mailFrom,
            @Value("${nicheflow.frontend-url:http://localhost:5173}")
            String frontendUrl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.mailFrom = mailFrom;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.secureRandom = new SecureRandom();
    }

    @Transactional
    public void requestReset(String email) {
        JavaMailSender mailSender = configuredMailSender();
        userRepository.findByEmail(normalize(email))
                .filter(user -> !user.isDeleted())
                .ifPresent(user -> {
            tokenRepository.deleteForUserId(user.getId());

            String rawToken = generateToken();
            PasswordResetToken resetToken = tokenRepository.saveAndFlush(
                    new PasswordResetToken(user, hashToken(rawToken),
                            Instant.now().plus(TOKEN_LIFETIME)));
            try {
                sendResetEmail(mailSender, user, rawToken);
            } catch (MailException deliveryFailure) {
                tokenRepository.delete(resetToken);
                LOGGER.error("Password reset email delivery failed for user id {}",
                        user.getId(), deliveryFailure);
            }
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String rawPassword) {
        Instant now = Instant.now();
        PasswordResetToken resetToken = tokenRepository
                .findByTokenHashAndExpiresAtAfterAndUsedAtIsNull(
                        hashToken(rawToken), now)
                .orElseThrow(InvalidPasswordResetTokenException::new);

        User user = resetToken.getUser();
        if (user.isDeleted()
                || tokenRepository.consumeIfValid(resetToken.getId(), now) != 1) {
            throw new InvalidPasswordResetTokenException();
        }

        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        userRepository.save(user);
    }

    private JavaMailSender configuredMailSender() {
        if (mailHost.isBlank() || mailFrom.isBlank()) {
            throw new PasswordResetUnavailableException();
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new PasswordResetUnavailableException();
        }
        return mailSender;
    }

    private void sendResetEmail(JavaMailSender mailSender, User user,
            String rawToken) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("Reset your NicheFlow password");
        message.setText("""
                A password reset was requested for your NicheFlow account.

                Use this link within 30 minutes to choose a new password:
                %s/reset-password?token=%s

                If you did not request this, you can ignore this email.
                """.formatted(frontendUrl, rawToken));
        mailSender.send(message);
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is not available",
                    unavailable);
        }
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

package com.nicheflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.nicheflow.TestUsers;
import com.nicheflow.exception.InvalidPasswordResetTokenException;
import com.nicheflow.exception.PasswordResetUnavailableException;
import com.nicheflow.model.PasswordResetToken;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.PasswordResetTokenRepository;
import com.nicheflow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender mailSender;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(userRepository, tokenRepository,
                passwordEncoder, mailSenderProvider, "smtp.example.com",
                "noreply@example.com", "http://localhost:5173/");
    }

    @Test
    void requestSendsOneTimeTokenButStoresOnlyItsHash() throws Exception {
        User user = TestUsers.withId(7L, "ada@example.com", "$2a$hash",
                Role.CUSTOMER);
        given(mailSenderProvider.getIfAvailable()).willReturn(mailSender);
        given(userRepository.findByEmail("ada@example.com"))
                .willReturn(Optional.of(user));
        given(tokenRepository.saveAndFlush(any(PasswordResetToken.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<PasswordResetToken> tokenCaptor =
                ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<SimpleMailMessage> mailCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        service.requestReset(" Ada@Example.com ");

        verify(tokenRepository).deleteForUserId(7L);
        verify(tokenRepository).saveAndFlush(tokenCaptor.capture());
        verify(mailSender).send(mailCaptor.capture());
        String link = mailCaptor.getValue().getText().lines()
                .filter(line -> line.contains("/reset-password?token="))
                .findFirst().orElseThrow();
        Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)")
                .matcher(link);
        assertThat(matcher.find()).isTrue();
        String rawToken = matcher.group(1);
        PasswordResetToken storedToken = tokenCaptor.getValue();
        assertThat(storedToken.getTokenHash()).isEqualTo(sha256(rawToken));
        assertThat(storedToken.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(storedToken.getExpiresAt())
                .isAfter(Instant.now().plusSeconds(29 * 60))
                .isBefore(Instant.now().plusSeconds(31 * 60));
        assertThat(mailCaptor.getValue().getTo())
                .containsExactly("ada@example.com");
    }

    @Test
    void unknownEmailDoesNotSendEmailOrCreateAToken() {
        given(mailSenderProvider.getIfAvailable()).willReturn(mailSender);
        given(userRepository.findByEmail("nobody@example.com"))
                .willReturn(Optional.empty());

        service.requestReset("nobody@example.com");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(tokenRepository, never())
                .saveAndFlush(any(PasswordResetToken.class));
    }

    @Test
    void deletedAccountDoesNotReceivePasswordResetEmail() {
        User user = TestUsers.withId(17L, "gone@example.com", "$2a$hash",
                Role.CUSTOMER);
        user.anonymize();
        given(mailSenderProvider.getIfAvailable()).willReturn(mailSender);
        given(userRepository.findByEmail("gone@example.com"))
                .willReturn(Optional.of(user));

        service.requestReset("gone@example.com");

        verify(tokenRepository, never()).deleteForUserId(17L);
        verify(tokenRepository, never())
                .saveAndFlush(any(PasswordResetToken.class));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void resetConsumesTokenAndStoresOnlyEncodedPassword() throws Exception {
        String token = "opaque-reset-token";
        User user = TestUsers.withId(8L, "ada@example.com", "$2a$old",
                Role.CUSTOMER);
        PasswordResetToken resetToken = new PasswordResetToken(user,
                sha256(token), Instant.now().plusSeconds(60));
        ReflectionTestUtils.setField(resetToken, "id", 4L);
        given(tokenRepository
                .findByTokenHashAndExpiresAtAfterAndUsedAtIsNull(
                        eq(sha256(token)), any(Instant.class)))
                .willReturn(Optional.of(resetToken));
        given(tokenRepository.consumeIfValid(
                org.mockito.ArgumentMatchers.eq(4L), any(Instant.class)))
                .willReturn(1);
        given(passwordEncoder.encode("new-password"))
                .willReturn("$2a$encoded-new-password");

        service.resetPassword(token, "new-password");

        verify(userRepository).save(user);
        assertThat(user.getPasswordHash())
                .isEqualTo("$2a$encoded-new-password")
                .isNotEqualTo("new-password");
    }

    @Test
    void resetRejectsAnInvalidOrExpiredToken() {
        given(tokenRepository
                .findByTokenHashAndExpiresAtAfterAndUsedAtIsNull(
                        any(), any(Instant.class)))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetPassword("expired", "new-password"))
                .isInstanceOf(InvalidPasswordResetTokenException.class);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resetRejectsTokenAssociatedWithDeletedAccount() throws Exception {
        String token = "opaque-reset-token";
        User user = TestUsers.withId(8L, "ada@example.com", "$2a$old",
                Role.CUSTOMER);
        PasswordResetToken resetToken = new PasswordResetToken(user,
                sha256(token), Instant.now().plusSeconds(60));
        ReflectionTestUtils.setField(resetToken, "id", 4L);
        user.anonymize();
        given(tokenRepository
                .findByTokenHashAndExpiresAtAfterAndUsedAtIsNull(
                        eq(sha256(token)), any(Instant.class)))
                .willReturn(Optional.of(resetToken));

        assertThatThrownBy(() -> service.resetPassword(token, "new-password"))
                .isInstanceOf(InvalidPasswordResetTokenException.class);

        verify(tokenRepository, never())
                .consumeIfValid(eq(4L), any(Instant.class));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resetRequestFailsWhenEmailDeliveryIsNotConfigured() {
        PasswordResetService unavailable = new PasswordResetService(
                userRepository, tokenRepository, passwordEncoder,
                mailSenderProvider, "", "", "http://localhost:5173");

        assertThatThrownBy(() -> unavailable.requestReset("ada@example.com"))
                .isInstanceOf(PasswordResetUnavailableException.class);
        verify(userRepository, never()).findByEmail(any());
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}

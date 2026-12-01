package com.nicheflow.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.nicheflow.config.SecurityConfig;
import com.nicheflow.exception.GlobalExceptionHandler;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.UserRepository;
import com.nicheflow.service.AuthService;
import com.nicheflow.service.JwtService;
import com.nicheflow.service.PasswordResetService;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, AuthService.class})
class AuthPasswordBoundaryTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @Test
    void bcryptLoginRejectsExtraCharactersAfterIts72ByteLimit()
            throws Exception {
        String email = "long-password@example.com";
        String password = "a".repeat(72);
        AtomicReference<User> registered = new AtomicReference<>();
        given(userRepository.existsByEmail(email)).willReturn(false);
        given(userRepository.saveAndFlush(any(User.class))).willAnswer(call -> {
            User user = call.getArgument(0);
            registered.set(user);
            return user;
        });
        given(userRepository.findByEmail(email))
                .willAnswer(call -> Optional.ofNullable(registered.get()));
        given(jwtService.issue(any())).willReturn("a.jwt.token");
        given(jwtService.expiresInSeconds()).willReturn(3600L);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Demo User","email":"%s","password":"%s","role":"CUSTOMER"}
                        """.formatted(email, password)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, "b" + password.substring(1))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password + "X")))
                .andExpect(status().isUnauthorized());
    }
}

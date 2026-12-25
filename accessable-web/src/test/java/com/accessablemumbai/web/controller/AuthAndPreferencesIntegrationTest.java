package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthAndPreferencesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registerHashesPasswordIgnoresClientRoleCreatesPreferencesAndRejectsDuplicates() throws Exception {
        String rawPassword = "QaSafePassword!23";
        String email = "qa_register_test@example.invalid";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "QA Test User",
                                  "email": "%s",
                                  "password": "%s",
                                  "role": "ADMIN"
                                }
                                """.formatted(email, rawPassword)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        UserEntity saved = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals(UserRole.USER, saved.getRole());
        assertNotEquals(rawPassword, saved.getPasswordHash());
        assertTrue(passwordEncoder.matches(rawPassword, saved.getPasswordHash()));

        // Case-insensitive duplicate registration must return 409 Conflict.
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "QA Duplicate",
                                  "email": "QA_REGISTER_TEST@EXAMPLE.INVALID",
                                  "password": "%s"
                                }
                                """.formatted(rawPassword)))
                .andExpect(status().isConflict());
    }

    @Test
    void loginSessionAllowsOwnPreferencesOnlyAndRejectsBadPassword() throws Exception {
        String emailA = "qa_owner_a@example.invalid";
        String emailB = "qa_owner_b@example.invalid";
        String password = "QaSafePassword!23";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Owner A","email":"%s","password":"%s"}
                                """.formatted(emailA, password)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Owner B","email":"%s","password":"%s"}
                                """.formatted(emailB, password)))
                .andExpect(status().isCreated());

        long userIdA = userRepository.findByEmailIgnoreCase(emailA).orElseThrow().getUserId();
        long userIdB = userRepository.findByEmailIgnoreCase(emailB).orElseThrow().getUserId();

        // Wrong password rejected.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"WrongPassword!"}
                                """.formatted(emailA)))
                .andExpect(status().isUnauthorized());

        // Valid login establishes session for Owner A.
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(emailA, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userIdA))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession sessionA = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(sessionA);

        // Owner A updates preferences; even if userIdB is sent in payload, only Owner A's row updates.
        mockMvc.perform(put("/api/preferences")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": %d,
                                  "stepFree": false,
                                  "avoidUnknown": true,
                                  "minWidthCm": 95.00,
                                  "maxSlopePercent": 5.00,
                                  "highContrast": true
                                }
                                """.formatted(userIdB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userIdA))
                .andExpect(jsonPath("$.stepFree").value(false))
                .andExpect(jsonPath("$.avoidUnknown").value(true))
                .andExpect(jsonPath("$.highContrast").value(true));

        // Owner B logs in and still sees their own untouched defaults.
        MvcResult loginB = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(emailB, password)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession sessionB = (MockHttpSession) loginB.getRequest().getSession(false);
        mockMvc.perform(get("/api/preferences").session(sessionB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userIdB))
                .andExpect(jsonPath("$.stepFree").value(true))
                .andExpect(jsonPath("$.avoidUnknown").value(false))
                .andExpect(jsonPath("$.highContrast").value(false));
    }
}

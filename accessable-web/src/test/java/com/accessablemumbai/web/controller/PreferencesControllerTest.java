package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.dto.PreferencesResponse;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.security.SecurityConfig;
import com.accessablemumbai.web.service.PreferencesService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PreferencesController.class)
@Import(SecurityConfig.class)
class PreferencesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PreferencesService preferencesService;

    @Test
    void unauthenticatedRequestsAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/preferences"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stepFree\": true}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getPreferencesUsesAuthenticatedPrincipalIdAndIgnoresClientUserIdParam() throws Exception {
        AppUserPrincipal principal = new AppUserPrincipal(
                15L, "Rohan", "rohan@example.invalid", "$2a$10$hash", UserRole.USER);
        when(preferencesService.getForUser(15L)).thenReturn(new PreferencesResponse(
                15L, true, false, new BigDecimal("120.00"), new BigDecimal("8.00"),
                false, false, false, false, false, false, false));

        mockMvc.perform(get("/api/preferences?userId=999").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(15))
                .andExpect(jsonPath("$.stepFree").value(true));

        verify(preferencesService).getForUser(15L);
    }

    @Test
    void updatePreferencesRejectsOutOfRangeWidthAndSlope() throws Exception {
        AppUserPrincipal principal = new AppUserPrincipal(
                15L, "Rohan", "rohan@example.invalid", "$2a$10$hash", UserRole.USER);

        mockMvc.perform(put("/api/preferences")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "minWidthCm": -10.00,
                                  "maxSlopePercent": 150.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.minWidthCm").exists())
                .andExpect(jsonPath("$.fields.maxSlopePercent").exists());
    }

    @Test
    void updatePreferencesSavesForAuthenticatedOwnerOnly() throws Exception {
        AppUserPrincipal principal = new AppUserPrincipal(
                15L, "Rohan", "rohan@example.invalid", "$2a$10$hash", UserRole.USER);
        when(preferencesService.updateForUser(eq(15L), any())).thenReturn(new PreferencesResponse(
                15L, true, true, new BigDecimal("110.00"), new BigDecimal("6.50"),
                true, true, false, true, true, false, false));

        mockMvc.perform(put("/api/preferences")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 999,
                                  "stepFree": true,
                                  "avoidUnknown": true,
                                  "minWidthCm": 110.00,
                                  "maxSlopePercent": 6.50,
                                  "voiceAssistance": true,
                                  "tactileGuidance": true,
                                  "highContrast": true,
                                  "largeText": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(15))
                .andExpect(jsonPath("$.avoidUnknown").value(true))
                .andExpect(jsonPath("$.highContrast").value(true));

        verify(preferencesService).updateForUser(eq(15L), any());
    }
}

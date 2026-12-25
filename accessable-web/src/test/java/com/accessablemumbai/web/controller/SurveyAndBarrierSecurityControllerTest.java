package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.security.SecurityConfig;
import com.accessablemumbai.web.service.BarrierService;
import com.accessablemumbai.web.service.SurveyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({BarrierController.class, SurveyController.class, AdminReviewController.class})
@Import(SecurityConfig.class)
class SurveyAndBarrierSecurityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BarrierService barrierService;

    @MockitoBean
    private SurveyService surveyService;

    @Test
    void publicCanReadPublishedBarriersWhileWriteAndAdminEndpointsRequireAuth() throws Exception {
        when(barrierService.listPublishedBarriers()).thenReturn(List.of());

        mockMvc.perform(get("/api/barriers")).andExpect(status().isOk());

        mockMvc.perform(post("/api/barriers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/surveys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/surveys/1/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminAndRegularUserRolesAreForbiddenFromAdminAndVolunteerEndpoints() throws Exception {
        AppUserPrincipal regularUser = new AppUserPrincipal(
                10L, "Regular User", "user@example.invalid", "$2a$10$hash", UserRole.USER);
        AppUserPrincipal volunteer = new AppUserPrincipal(
                11L, "Volunteer", "vol@example.invalid", "$2a$10$hash", UserRole.VOLUNTEER);

        mockMvc.perform(post("/api/surveys")
                        .with(user(regularUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surveyType\":\"PLACE\",\"placeId\":1,\"payload\":{\"overallAccessibilityStatus\":\"ACCESSIBLE\"}}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/surveys/1/review")
                        .with(user(regularUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/surveys/1/review")
                        .with(user(volunteer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/barriers/1/review")
                        .with(user(volunteer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());
    }
}

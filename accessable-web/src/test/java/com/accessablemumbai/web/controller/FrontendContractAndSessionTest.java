package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verifies exact JSON contracts, session lifecycle, logout invalidation, and same-origin security defaults. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FrontendContractAndSessionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlaceRepository placeRepository;

    @Test
    void staticIndexAndDiagnosticEndpointsMatchContract() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AccessAble Mumbai")));

        mockMvc.perform(get("/assets/favicon.svg"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/css/day3-accessibility.css"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project").value("AccessAble Mumbai"))
                .andExpect(jsonPath("$.pilotArea").value("Thakur Village, Kandivali East"))
                .andExpect(jsonPath("$.status").value("backend-foundation-ready"));
    }

    @Test
    void placeJsonShapeMatchesFrontendExpectations() throws Exception {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(-930001L);
        place.setName("Contract Test Park");
        place.setCategory("park");
        place.setLatitude(new BigDecimal("19.2059442"));
        place.setLongitude(new BigDecimal("72.8745916"));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity saved = placeRepository.saveAndFlush(place);

        mockMvc.perform(get("/api/places").param("query", "Contract Test Park"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(saved.getPlaceId()))
                .andExpect(jsonPath("$[0].name").value("Contract Test Park"))
                .andExpect(jsonPath("$[0].category").value("park"))
                .andExpect(jsonPath("$[0].latitude").value(19.2059442))
                .andExpect(jsonPath("$[0].longitude").value(72.8745916))
                .andExpect(jsonPath("$[0].accessibilityStatus").value("UNKNOWN"));

        mockMvc.perform(get("/api/places/{id}", saved.getPlaceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getPlaceId()))
                .andExpect(jsonPath("$.accessibilityStatus").value("UNKNOWN"));

        mockMvc.perform(get("/api/places/99999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginSetsSessionPersistsAcrossRequestsAndLogoutInvalidatesIt() throws Exception {
        String email = "qa_session_contract@example.invalid";
        String password = "StrongPassword123";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Session User",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.role").value("USER"));

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        // Session persists across authenticated requests.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(put("/api/preferences")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stepFree": true,
                                  "avoidUnknown": true,
                                  "minWidthCm": 120.00,
                                  "maxSlopePercent": 5.00,
                                  "voiceAssistance": true,
                                  "tactileGuidance": false,
                                  "audibleGuidance": false,
                                  "highContrast": true,
                                  "largeText": false,
                                  "visualGuidance": false,
                                  "vibrationGuidance": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avoidUnknown").value(true))
                .andExpect(jsonPath("$.voiceAssistance").value(true))
                .andExpect(jsonPath("$.highContrast").value(true));

        PlaceEntity targetPlace = new PlaceEntity();
        targetPlace.setOsmId(-930002L);
        targetPlace.setName("Session Barrier Place");
        targetPlace.setCategory("park");
        targetPlace.setLatitude(new BigDecimal("19.2059442"));
        targetPlace.setLongitude(new BigDecimal("72.8745916"));
        targetPlace.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity savedPlace = placeRepository.saveAndFlush(targetPlace);

        mockMvc.perform(post("/api/barriers")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "barrierType": "BROKEN_FOOTPATH",
                                  "description": "Session-authenticated barrier report",
                                  "latitude": 19.2059442,
                                  "longitude": 72.8745916,
                                  "placeId": %d
                                }
                                """.formatted(savedPlace.getPlaceId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        // Logout returns 204 and invalidates session.
        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        assertTrue(session.isInvalid());

        // Guest requests without a valid session return 204 on /api/auth/me.
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isNoContent());

        // Protected endpoints still require authentication.
        mockMvc.perform(get("/api/preferences"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/barriers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"barrierType\":\"OTHER\",\"description\":\"Unauth\",\"latitude\":19.2,\"longitude\":72.8,\"placeId\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsRemainsSameOriginByDefaultAndValidationReturnsErrorFieldsShape() throws Exception {
        // Disallow arbitrary cross-origin preflight with credentials.
        mockMvc.perform(options("/api/places")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        // Non-API POST still enforces CSRF (CSRF is not disabled globally).
        mockMvc.perform(post("/non-api-endpoint"))
                .andExpect(status().isForbidden());

        // Validation error returns { error, fields } expected by js/api.js.
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "X",
                                  "email": "bad-email",
                                  "password": "123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"))
                .andExpect(jsonPath("$.fields.name").exists())
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }
}

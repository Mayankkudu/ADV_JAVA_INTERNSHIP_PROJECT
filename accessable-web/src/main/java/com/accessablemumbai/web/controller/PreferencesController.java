package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.dto.PreferencesResponse;
import com.accessablemumbai.web.dto.PreferencesUpdateRequest;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.service.PreferencesService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes accessibility and UI preferences strictly for the authenticated user. */
@RestController
@RequestMapping("/api/preferences")
public class PreferencesController {

    private final PreferencesService preferencesService;

    public PreferencesController(PreferencesService preferencesService) {
        this.preferencesService = preferencesService;
    }

    @GetMapping
    public PreferencesResponse getOwn(@AuthenticationPrincipal AppUserPrincipal principal) {
        return preferencesService.getForUser(principal.getUserId());
    }

    @PutMapping
    public PreferencesResponse updateOwn(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody PreferencesUpdateRequest request) {
        return preferencesService.updateForUser(principal.getUserId(), request);
    }
}

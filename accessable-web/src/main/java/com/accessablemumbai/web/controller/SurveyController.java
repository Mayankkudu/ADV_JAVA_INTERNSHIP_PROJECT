package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.dto.SurveyResponse;
import com.accessablemumbai.web.dto.SurveySubmissionRequest;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.service.SurveyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Endpoints for volunteer survey submissions (always staged as {@code PENDING}). */
@RestController
@RequestMapping("/api/surveys")
public class SurveyController {

    private final SurveyService surveyService;

    public SurveyController(SurveyService surveyService) {
        this.surveyService = surveyService;
    }

    @PostMapping
    public ResponseEntity<SurveyResponse> submit(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody SurveySubmissionRequest request) {
        SurveyResponse created = surveyService.submitSurvey(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<SurveyResponse> list(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) ReviewStatus status) {
        return surveyService.listSurveys(principal.getUserId(), principal.getRole(), status);
    }
}

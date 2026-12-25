package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.dto.BarrierResponse;
import com.accessablemumbai.web.dto.ReviewRequest;
import com.accessablemumbai.web.dto.SurveyResponse;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.service.BarrierService;
import com.accessablemumbai.web.service.SurveyService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** ADMIN-only endpoints for reviewing staged surveys and barrier reports. */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReviewController {

    private final SurveyService surveyService;
    private final BarrierService barrierService;

    public AdminReviewController(SurveyService surveyService, BarrierService barrierService) {
        this.surveyService = surveyService;
        this.barrierService = barrierService;
    }

    @GetMapping("/surveys")
    public List<SurveyResponse> listSurveys(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) ReviewStatus status) {
        return surveyService.listSurveys(principal.getUserId(), UserRole.ADMIN, status);
    }

    @PostMapping("/surveys/{surveyId}/review")
    public SurveyResponse reviewSurvey(
            @PathVariable long surveyId,
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody ReviewRequest request) {
        return surveyService.reviewSurvey(surveyId, principal.getUserId(), request);
    }

    @GetMapping("/barriers")
    public List<BarrierResponse> listBarriers(@RequestParam(required = false) ReviewStatus status) {
        return barrierService.listForAdmin(status);
    }

    @PostMapping("/barriers/{barrierId}/review")
    public BarrierResponse reviewBarrier(
            @PathVariable long barrierId,
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody ReviewRequest request) {
        return barrierService.reviewBarrier(barrierId, principal.getUserId(), request);
    }
}

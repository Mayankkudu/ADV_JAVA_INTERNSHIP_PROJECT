package com.accessablemumbai.web.controller;

import com.accessablemumbai.core.model.RouteResult;
import com.accessablemumbai.web.dto.RouteCalculationRequest;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.service.RouteCalculationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes accessibility-aware pedestrian route calculation. */
@RestController
@RequestMapping("/api/routes")
public class RouteController {

    private final RouteCalculationService routeCalculationService;

    public RouteController(RouteCalculationService routeCalculationService) {
        this.routeCalculationService = routeCalculationService;
    }

    @PostMapping("/calculate")
    public RouteResult calculate(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody RouteCalculationRequest request) {
        Long userId = principal == null ? null : principal.getUserId();
        return routeCalculationService.calculate(request, userId);
    }
}

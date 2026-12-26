package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.dto.BarrierResponse;
import com.accessablemumbai.web.dto.BarrierSubmissionRequest;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.accessablemumbai.web.service.BarrierService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Public barrier read endpoint and authenticated barrier reporting endpoint. */
@RestController
@RequestMapping("/api/barriers")
public class BarrierController {

    private final BarrierService barrierService;

    public BarrierController(BarrierService barrierService) {
        this.barrierService = barrierService;
    }

    @GetMapping
    public List<BarrierResponse> listPublished() {
        return barrierService.listPublishedBarriers();
    }

    @PostMapping
    public ResponseEntity<BarrierResponse> submit(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody BarrierSubmissionRequest request) {
        BarrierResponse created = barrierService.submitBarrier(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}

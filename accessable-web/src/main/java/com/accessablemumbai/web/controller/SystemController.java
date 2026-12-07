package com.accessablemumbai.web.controller;

import com.accessablemumbai.core.ProjectConstants;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Small Phase 0 endpoint used to verify backend wiring. */
@RestController
@RequestMapping("/api/system")
public class SystemController {
    @GetMapping("/info")
    public Map<String, Object> info() {
        return Map.of(
                "project", ProjectConstants.PROJECT_NAME,
                "pilotArea", "Thakur Village, Kandivali East",
                "status", "backend-foundation-ready");
    }
}

package com.accessablemumbai.web.dto;

import com.accessablemumbai.web.persistence.entity.VerificationDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Admin review payload for surveys and barriers. */
public record ReviewRequest(
        @NotNull(message = "Decision is required")
        VerificationDecision decision,

        @Size(max = 1000, message = "Notes must be at most 1000 characters")
        String notes) {
}

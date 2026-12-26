package com.accessablemumbai.web.dto;

/** Public user representation returned by auth endpoints; never exposes {@code password_hash}. */
public record AuthUserResponse(
        Long userId,
        String name,
        String email,
        String role) {
}

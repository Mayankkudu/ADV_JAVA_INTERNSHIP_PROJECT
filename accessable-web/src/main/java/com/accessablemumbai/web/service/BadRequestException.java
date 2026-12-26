package com.accessablemumbai.web.service;

/** Thrown when request business/target invariants fail (mapped to HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}

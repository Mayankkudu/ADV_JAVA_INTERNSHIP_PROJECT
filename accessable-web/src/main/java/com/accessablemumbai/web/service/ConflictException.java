package com.accessablemumbai.web.service;

/** Thrown when an operation conflicts with current workflow state (mapped to HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}

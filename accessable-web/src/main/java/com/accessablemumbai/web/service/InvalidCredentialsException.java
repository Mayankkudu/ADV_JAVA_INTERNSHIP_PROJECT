package com.accessablemumbai.web.service;

/** Thrown when authentication fails for email/password login. */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException(String message) {
        super(message);
    }
}

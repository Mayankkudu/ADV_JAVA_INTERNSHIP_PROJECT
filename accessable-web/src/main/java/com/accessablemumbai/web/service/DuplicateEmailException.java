package com.accessablemumbai.web.service;

/** Thrown when registration attempts to reuse an existing email address. */
public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException(String message) {
        super(message);
    }
}

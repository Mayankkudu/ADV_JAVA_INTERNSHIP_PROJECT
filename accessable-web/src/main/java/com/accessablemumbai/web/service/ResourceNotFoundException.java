package com.accessablemumbai.web.service;

/** Thrown when a requested entity cannot be found. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

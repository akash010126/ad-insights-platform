package com.adinsights.domain;

/** The caller asked for something invalid. Mapped to HTTP 400. */
public class InvalidQueryException extends RuntimeException {
    public InvalidQueryException(String message) {
        super(message);
    }
}

package com.example.demo.exception;

/** Thrown when no virtual card exists for the given id. Mapped to HTTP 404. */
public class CardNotFoundException extends RuntimeException {

    public CardNotFoundException(String message) {
        super(message);
    }
}

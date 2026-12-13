package com.example.demo.exception;

/** Thrown when activating a card that is already active. Mapped to HTTP 409. */
public class CardAlreadyActiveException extends RuntimeException {

    public CardAlreadyActiveException(String message) {
        super(message);
    }
}

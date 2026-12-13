package com.example.demo.exception;

/** Thrown when an applicant already has an approved application. Mapped to HTTP 409. */
public class DuplicateApplicationException extends RuntimeException {

    public DuplicateApplicationException(String message) {
        super(message);
    }
}
package com.sics.core.model;

/** Thrown when attempting to book a seat that was already reserved by another user. */
public class SeatAlreadyBookedException extends RuntimeException {
    public SeatAlreadyBookedException(String message) {
        super(message);
    }
}

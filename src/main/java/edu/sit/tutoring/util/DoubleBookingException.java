package edu.sit.tutoring.util;

/**
 * A space is already booked for part of the requested window (FR-24).
 *
 * <p>It is its own type rather than a plain {@link IllegalArgumentException} because the
 * screen says something different about it: an invalid date is a mistake in the form, while
 * a clash is a fact about the world — "somebody was faster". The message names the
 * conflicting time, so the person can pick another one without guessing.
 */
public final class DoubleBookingException extends RuntimeException {

    public DoubleBookingException(String message) {
        super(message);
    }
}

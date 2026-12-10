package edu.sit.tutoring.util;

/**
 * No space is suitable for this booking (FR-26): it is too small for a pair, or nothing of
 * the right kind is free at that time.
 *
 * <p>A separate type from {@link DoubleBookingException} because the two ask for different
 * reactions: a clash means "choose another time", this means "choose another space".
 */
public final class SpaceFullException extends RuntimeException {

    public SpaceFullException(String message) {
        super(message);
    }
}

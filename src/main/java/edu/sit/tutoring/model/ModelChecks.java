package edu.sit.tutoring.model;

/**
 * Guard clauses shared by the model classes.
 *
 * <p>Package-private on purpose: it is an implementation detail of {@code model}, not a
 * utility the services or the UI may call. The model layer is allowed to depend on
 * nothing, so it cannot borrow {@code util.InputValidator} (which is a Day 7 file and
 * works on form input, not on constructor arguments).
 */
final class ModelChecks {

    private ModelChecks() {
    }

    /**
     * Rejects a missing or whitespace-only value.
     *
     * <p>The value is returned unchanged rather than trimmed: trimming here would hide a
     * formatting decision from the service layer, which is where input is normalised.
     *
     * @throws IllegalArgumentException if the value is null, empty or only whitespace
     */
    static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    /** Rejects zero and negative numbers for fields that make no sense at or below zero. */
    static int requirePositive(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be greater than zero, was " + value);
        }
        return value;
    }
}

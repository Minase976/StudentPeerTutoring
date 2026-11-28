package edu.sit.tutoring.util;

/**
 * A failed sign-in, or a failed "prove you know the current password" check.
 *
 * <p>The message is deliberately the same for every cause — unknown username, wrong
 * password, deactivated account — because a message that distinguishes them tells an
 * attacker which half of a guess was right. "Incorrect username or password" leaks nothing,
 * and the honest user who mistyped one of them is not helped by knowing which.
 *
 * <p>It is unchecked so that a controller can catch exactly this type and let everything
 * else (a {@code DataAccessException}, a bug) surface as itself.
 */
public class InvalidLoginException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Written once here so no caller can invent a differently-worded variant. */
    public static final String NEUTRAL_MESSAGE = "Incorrect username or password.";

    public InvalidLoginException() {
        super(NEUTRAL_MESSAGE);
    }

    /**
     * For the one case where silence would be hostile: changing a password and being told
     * the current one is wrong. That is not a login, so there is no username to protect.
     */
    public InvalidLoginException(String message) {
        super(message);
    }
}

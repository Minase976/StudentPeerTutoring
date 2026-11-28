package edu.sit.tutoring.util;

import java.nio.file.Path;

/**
 * The one exception type the data layer throws, so nothing above it ever sees a raw
 * {@code IOException}.
 *
 * <p>It is unchecked because the alternative — declaring {@code throws DataAccessException}
 * on every service method that eventually saves — would push file handling into the service
 * signatures, and the services are not allowed to know that files exist (architecture rule
 * 2). Callers that care (the controllers) catch it and show {@link #getMessage()}; the
 * message is written for the person reading the banner, not for a log file.
 *
 * <p>The cause is kept attached: the banner says what the user can do, and the stack trace
 * still says which file and which {@code IOException} it really was.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * "Your change is in memory only" is the important half: the write failed, so the
     * collections are ahead of the file, and the user has to be told before they close the
     * window and lose the edit.
     */
    public static DataAccessException saveFailed(Path file, Throwable cause) {
        return new DataAccessException(
                "Could not save data (" + file.getFileName()
                        + "). Your change is in memory only — check the data folder, then save again.",
                cause);
    }

    /**
     * A failed read is reported but does not stop startup: the caller decides whether an
     * empty list is acceptable for that file. It usually is on a first run.
     */
    public static DataAccessException loadFailed(Path file, Throwable cause) {
        return new DataAccessException(
                "Could not read " + file.getFileName()
                        + ". The file is open in another program, or not readable.",
                cause);
    }
}

package edu.sit.tutoring.util;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Every rule about what a person may type, and every sentence they read when a field is
 * wrong (D7).
 *
 * <p>It exists for two reasons. First, a form has to be able to report <em>all</em> its
 * problems at once (see {@link Form}); doing that with exceptions means catching one,
 * fixing it, and being told about the next. Second, the services and the screens must use
 * the same words: "Use at least 8 characters for your password." is written once here,
 * thrown by {@code AuthService} and shown by {@code RegisterController}, so the two cannot
 * drift apart.
 *
 * <p>Nothing here touches JavaFX or the store — it is a pure function of the text, which is
 * also why it is testable without a running application.
 */
public final class InputValidator {

    /** Shown by the register form and enforced by {@code AuthService}. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    private static final int MAX_USERNAME_LENGTH = 30;

    /* An address, not a specification: one @, no spaces, and a dot in the domain. Anything
     * stricter rejects legitimate university addresses; anything looser accepts "amina". */
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    public static final String CREDENTIALS_REQUIRED = "Enter your username and password.";
    public static final String NAME_REQUIRED = "Enter your full name.";
    public static final String USERNAME_REQUIRED = "Choose a username.";
    public static final String USERNAME_HAS_SPACES = "A username cannot contain spaces.";
    public static final String USERNAME_TOO_LONG =
            "Keep your username to " + MAX_USERNAME_LENGTH + " characters or fewer.";
    public static final String EMAIL_REQUIRED = "Enter your email address.";
    public static final String EMAIL_INVALID =
            "Enter a valid email address, e.g. name@student.sit.edu.";
    public static final String PROGRAM_REQUIRED = "Enter your programme.";
    public static final String YEAR_INVALID = "Enter your year of study as a number, e.g. 2.";
    public static final String PASSWORD_REQUIRED = "Enter your password.";
    public static final String PASSWORD_TOO_SHORT =
            "Use at least " + MIN_PASSWORD_LENGTH + " characters for your password.";
    public static final String PASSWORD_MISMATCH = "The two passwords do not match.";
    public static final String TIME_INVALID = "Enter a time as HH:mm, e.g. 09:00.";
    public static final String DATE_REQUIRED = "Choose a first and last date for the range.";
    public static final String SEATS_INVALID =
            "Enter the number of seats as a whole number, e.g. 4.";

    private InputValidator() {
    }

    // ------------------------------------------------------------------ checks (null = fine)

    /** @return the sentence to show, or {@code null} when the value is acceptable */
    public static String textProblem(String value, String message) {
        return value == null || value.isBlank() ? message : null;
    }

    public static String usernameProblem(String value) {
        String missing = textProblem(value, USERNAME_REQUIRED);
        if (missing != null) {
            return missing;
        }
        String trimmed = value.trim();
        if (hasWhitespace(trimmed)) {
            return USERNAME_HAS_SPACES;
        }
        return trimmed.length() > MAX_USERNAME_LENGTH ? USERNAME_TOO_LONG : null;
    }

    /** True when the text holds a space or any other whitespace character. */
    public static boolean hasWhitespace(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    public static String emailProblem(String value) {
        String missing = textProblem(value, EMAIL_REQUIRED);
        if (missing != null) {
            return missing;
        }
        return EMAIL.matcher(value.trim()).matches() ? null : EMAIL_INVALID;
    }

    public static String yearProblem(String text) {
        if (text == null || text.isBlank()) {
            return YEAR_INVALID;
        }
        try {
            return Integer.parseInt(text.trim()) > 0 ? null : YEAR_INVALID;
        } catch (NumberFormatException notANumber) {
            return YEAR_INVALID;
        }
    }

    public static String passwordProblem(char[] password) {
        if (password == null || password.length == 0) {
            return PASSWORD_REQUIRED;
        }
        return password.length < MIN_PASSWORD_LENGTH ? PASSWORD_TOO_SHORT : null;
    }

    /** @return the sentence to show, or {@code null} when the text is an HH:mm time */
    public static String timeProblem(String text) {
        if (text == null || text.isBlank()) {
            return TIME_INVALID;
        }
        try {
            LocalTime.parse(text.trim());
            return null;
        } catch (DateTimeParseException notATime) {
            return TIME_INVALID;
        }
    }

    /** @return the sentence to show, or {@code null} when a date was chosen */
    public static String dateProblem(LocalDate date) {
        return date == null ? DATE_REQUIRED : null;
    }

    public static LocalTime requireTime(String text) {
        String problem = timeProblem(text);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return LocalTime.parse(text.trim());
    }

    public static LocalDate requireDate(LocalDate date) {
        String problem = dateProblem(date);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return date;
    }

    /** For seat counts and other small numbers a form collects as text. */
    public static int requireNumber(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(SEATS_INVALID);
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException(SEATS_INVALID);
        }
    }

    public static String confirmationProblem(char[] password, char[] confirmation) {
        char[] expected = password == null ? new char[0] : password;
        char[] given = confirmation == null ? new char[0] : confirmation;
        return Arrays.equals(expected, given) ? null : PASSWORD_MISMATCH;
    }

    // ------------------------------------------------------------------ checks (throw)

    /**
     * The service-side form of the same rule: it returns the trimmed value or throws with
     * the sentence a form would have shown. Services are not allowed to invent their own
     * wording, so this is how they report bad input.
     */
    public static String requireText(String value, String message) {
        String problem = textProblem(value, message);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return value.trim();
    }

    public static String requireUsername(String value) {
        String problem = usernameProblem(value);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return value.trim();
    }

    public static String requireEmail(String value) {
        String problem = emailProblem(value);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return value.trim();
    }

    public static void requirePassword(char[] password) {
        String problem = passwordProblem(password);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
    }

    public static int requireYear(int yearOfStudy) {
        if (yearOfStudy <= 0) {
            throw new IllegalArgumentException(YEAR_INVALID);
        }
        return yearOfStudy;
    }

    /**
     * Parses the year field. Safe to call once {@link #yearProblem} has accepted the text;
     * called on unvalidated text it throws the same sentence rather than a plain
     * {@link NumberFormatException}, so a caller that forgot the check still says something
     * a person can act on.
     */
    public static int yearOfStudy(String text) {
        try {
            return requireYear(Integer.parseInt(text.trim()));
        } catch (NumberFormatException | NullPointerException notANumber) {
            throw new IllegalArgumentException(YEAR_INVALID);
        }
    }

    // ------------------------------------------------------------------ collecting a form

    public static Form form() {
        return new Form();
    }

    /**
     * Collects one sentence per problem, so an empty submit can list every missing field
     * instead of only the first.
     */
    public static final class Form {

        private final List<String> messages = new ArrayList<>();

        private Form() {
        }

        public Form text(String value, String message) {
            add(textProblem(value, message));
            return this;
        }

        public Form username(String value) {
            add(usernameProblem(value));
            return this;
        }

        public Form email(String value) {
            add(emailProblem(value));
            return this;
        }

        public Form year(String text) {
            add(yearProblem(text));
            return this;
        }

        public Form password(char[] password, char[] confirmation) {
            String problem = passwordProblem(password);
            add(problem);
            // Only compare when there is something to compare: "they do not match" next to
            // "enter your password" would be a second complaint about the same empty box.
            if (problem == null) {
                add(confirmationProblem(password, confirmation));
            }
            return this;
        }

        public boolean isValid() {
            return messages.isEmpty();
        }

        public List<String> messages() {
            return Collections.unmodifiableList(messages);
        }

        /** One sentence per line, ready for a wrapping label. */
        public String summary() {
            return String.join("\n", messages);
        }

        private void add(String problem) {
            if (problem != null) {
                messages.add(problem);
            }
        }
    }
}

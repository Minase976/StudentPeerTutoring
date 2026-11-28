package edu.sit.tutoring.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.PeerMentor;
import edu.sit.tutoring.model.Student;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.util.InvalidLoginException;
import edu.sit.tutoring.util.PasswordUtil;

/**
 * Accounts: creating one, proving who you are, and changing a password (FR-01–FR-03).
 *
 * <p>This is the only class that knows both a plaintext password and the store. The
 * controller hands over what was typed and gets back a {@link User} or an exception; it
 * never sees a salt, a hash or a {@code PasswordUtil} call, so "no controller hashes
 * anything" is a fact about the dependencies rather than a promise (D6 done-criterion).
 *
 * <p>Persistence goes through {@link DataManager}: the service edits {@code AppData} and
 * asks the data layer to save (architecture rule 2 — no {@code java.io} or
 * {@code java.nio} in this package). If the save fails, {@code DataAccessException} propagates with its
 * "your change is in memory only" message, because the account really is usable until the
 * application closes.
 *
 * <p>Validation here is deliberately thin: presence, a minimum password length and a
 * duplicate check. Wording, field-by-field messages and form-level validation are Day 7's
 * {@code InputValidator}; duplicating that now would mean two places to change later.
 */
public final class AuthService {

    /** Matches the hint on the register form: "At least 8 characters". */
    public static final int MIN_PASSWORD_LENGTH = 8;

    private final DataManager manager;

    /** The application's single service instance, over the singleton store. */
    public AuthService() {
        this(DataManager.getInstance());
    }

    /** Lets a test point the service at a scratch folder instead of {@code data/}. */
    public AuthService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    /**
     * Creates an account, stores it and returns it.
     *
     * @param password    the plaintext, wiped by the caller; it is never kept here
     * @param program     read only for {@link UserRole#STUDENT}; pass {@code ""} otherwise
     * @param yearOfStudy read only for {@link UserRole#STUDENT}; pass {@code 0} otherwise
     * @throws IllegalArgumentException if a field is blank, the password is too short, the
     *                                  username is taken, or the role cannot self-register
     */
    public User register(String fullName, String username, String email, char[] password,
                         UserRole role, String program, int yearOfStudy) {
        Objects.requireNonNull(role, "role");

        String name = requireText(fullName, "Enter your full name.");
        String account = requireText(username, "Choose a username.");
        String address = requireText(email, "Enter your email address.");
        requireUsablePassword(password);

        // Case-insensitive because the store's index is: "Amina" and "amina" are one account.
        if (manager.getData().findByUsername(account).isPresent()) {
            throw new IllegalArgumentException(
                    "That username is already taken. Try another one.");
        }

        String salt = PasswordUtil.newSaltBase64();
        String hash = PasswordUtil.hash(password, salt);
        String id = manager.nextId(DataManager.ID_USER);
        LocalDate today = LocalDate.now();

        User user = switch (role) {
            case STUDENT -> new Student(id, name, account, address, salt, hash, true, today,
                    requireText(program, "Enter your programme."),
                    requirePositiveYear(yearOfStudy),
                    List.of(), List.of());
            case PEER_MENTOR -> new PeerMentor(id, name, account, address, salt, hash, true,
                    today, List.of(), null);
            // Not a self-service role: an administrator deactivates accounts and edits the
            // catalogue, so letting anyone tick "Administrator" would hand out that power.
            case ADMINISTRATOR -> throw new IllegalArgumentException(
                    "Administrator accounts are created by the school, not from this form.");
        };

        manager.getData().addUser(user);
        manager.saveUsers();
        return user;
    }

    /**
     * Checks a username and password.
     *
     * @return the matching account
     * @throws InvalidLoginException for an unknown username, a wrong password, or a blank
     *                               field — always with the same neutral message (3.3)
     */
    public User login(String username, char[] password) {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            throw new InvalidLoginException();
        }

        User user = manager.getData().findByUsername(username).orElseThrow(InvalidLoginException::new);

        // verify() also covers corrupt stored material: it returns false instead of letting a
        // hand-edited row turn into a stack trace on the login screen.
        if (!PasswordUtil.verify(password, user.getPasswordSalt(), user.getPasswordHash())) {
            throw new InvalidLoginException();
        }
        return user;
    }

    /**
     * Replaces a password after checking the old one.
     *
     * <p>The account object is updated in place rather than replaced. Anything already
     * holding this {@code User} — a session, a screen — must see the new credentials; a fresh
     * object in the store would leave a stale copy behind that the next save would write back.
     *
     * @throws InvalidLoginException    if the current password is wrong
     * @throws IllegalArgumentException if the new password is too short
     */
    public void changePassword(User user, char[] currentPassword, char[] newPassword) {
        Objects.requireNonNull(user, "user");

        if (!PasswordUtil.verify(currentPassword, user.getPasswordSalt(), user.getPasswordHash())) {
            throw new InvalidLoginException("Your current password is not correct.");
        }
        requireUsablePassword(newPassword);

        String salt = PasswordUtil.newSaltBase64();
        user.changePassword(salt, PasswordUtil.hash(newPassword, salt));
        manager.saveUsers();
    }

    private static void requireUsablePassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Use at least " + MIN_PASSWORD_LENGTH + " characters for your password.");
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static int requirePositiveYear(int yearOfStudy) {
        if (yearOfStudy <= 0) {
            throw new IllegalArgumentException("Enter your year of study as a number, e.g. 2.");
        }
        return yearOfStudy;
    }
}

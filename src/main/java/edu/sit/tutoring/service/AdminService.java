package edu.sit.tutoring.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.util.InputValidator;

/**
 * The administrator's user list and subject catalogue (FR-10, FR-11).
 *
 * <p>Deactivation is a soft delete: the row stays, {@code active} turns false, and the
 * account stops being able to sign in (that refusal lives in {@code AuthService}, because
 * signing in is its business). Deleting a user instead would break every request and
 * reservation that names them, which is the rule this day is judged on.
 *
 * <p>The catalogue is the other half: every subject picker in the application is filled from
 * it, so adding a subject here is what makes it selectable on a profile. A rename keeps the
 * code, because users, requests and reservations all join on the code.
 */
public final class AdminService {

    private static final int MAX_SUBJECT_CODE_LENGTH = 10;

    private final DataManager manager;

    public AdminService() {
        this(DataManager.getInstance());
    }

    public AdminService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    // ------------------------------------------------------------------ users (FR-11)

    /** Every account, grouped by role and then by username so two listings read alike. */
    public List<User> listUsers() {
        List<User> users = new ArrayList<>(manager.getData().getUsers());
        users.sort(Comparator.comparing((User user) -> user.getRole().ordinal())
                .thenComparing(User::getUsername));
        return List.copyOf(users);
    }

    /**
     * Switches an account on or off.
     *
     * <p>The last active administrator is protected: deactivating them would leave nobody
     * able to reactivate anyone, and the store has no way back from that.
     *
     * @return the stored instance, so a table row refreshes in place
     * @throws IllegalArgumentException if the account is not in the store, or it is the last
     *                                  active administrator
     */
    public User setActive(User user, boolean active) {
        Objects.requireNonNull(user, "user");
        User stored = requireStored(user);

        if (!active && stored.getRole() == UserRole.ADMINISTRATOR && stored.isActive()
                && activeAdministrators() <= 1) {
            throw new IllegalArgumentException(
                    "This is the last active administrator. Create another one before "
                            + "deactivating this account.");
        }

        stored.setActive(active);
        manager.saveUsers();
        return stored;
    }

    // ------------------------------------------------------------------ catalogue (FR-10)

    public List<Subject> listSubjects() {
        List<Subject> catalogue = new ArrayList<>(manager.getData().getSubjects());
        catalogue.sort(Comparator.comparing(Subject::getCode));
        return List.copyOf(catalogue);
    }

    /**
     * Adds a subject to the catalogue.
     *
     * @throws IllegalArgumentException if the code or name is blank, the code is not a short
     *                                  single word, or the code is already taken
     */
    public Subject addSubject(String code, String name) {
        String subjectCode = requireNewCode(code);
        String subjectName = InputValidator.requireText(name, "Enter the subject name.");

        Subject subject = new Subject(subjectCode, subjectName);
        manager.getData().addSubject(subject);
        manager.saveSubjects();
        return subject;
    }

    /**
     * Changes the display name of a subject, keeping its code.
     *
     * <p>The code is the key used by every profile, request and reservation, so a rename may
     * not touch it; that is why this is not a general update.
     *
     * @throws IllegalArgumentException if the subject is unknown or the new name is blank
     */
    public Subject renameSubject(String code, String newName) {
        String subjectName = InputValidator.requireText(newName, "Enter the subject name.");
        Subject existing = findByCode(code).orElseThrow(() -> new IllegalArgumentException(
                "No subject with that code is in the catalogue."));

        Subject renamed = new Subject(existing.getCode(), subjectName);
        manager.getData().replaceSubject(existing, renamed);
        manager.saveSubjects();
        return renamed;
    }

    // ------------------------------------------------------------------ helpers

    private User requireStored(User user) {
        for (User stored : manager.getData().getUsers()) {
            if (stored.getId().equals(user.getId())) {
                return stored;
            }
        }
        throw new IllegalArgumentException("That account is no longer in the list.");
    }

    private long activeAdministrators() {
        long count = 0;
        for (User user : manager.getData().getUsers()) {
            if (user.getRole() == UserRole.ADMINISTRATOR && user.isActive()) {
                count++;
            }
        }
        return count;
    }

    private Optional<Subject> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String wanted = code.trim();
        for (Subject subject : manager.getData().getSubjects()) {
            if (subject.getCode().equalsIgnoreCase(wanted)) {
                return Optional.of(subject);
            }
        }
        return Optional.empty();
    }

    private String requireNewCode(String code) {
        String subjectCode = InputValidator.requireText(code, "Enter a subject code, e.g. CS102.");
        if (subjectCode.chars().anyMatch(Character::isWhitespace)
                || subjectCode.length() > MAX_SUBJECT_CODE_LENGTH) {
            throw new IllegalArgumentException("A subject code is one short word, e.g. CS102.");
        }
        if (findByCode(subjectCode).isPresent()) {
            throw new IllegalArgumentException("That subject code is already in the catalogue.");
        }
        return subjectCode.toUpperCase();
    }
}

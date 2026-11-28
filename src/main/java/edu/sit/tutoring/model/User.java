package edu.sit.tutoring.model;

import java.time.LocalDate;
import java.util.Objects;

import edu.sit.tutoring.model.enums.UserRole;

/**
 * Everything the three account types have in common: identity, login secrets, role and
 * the active flag an administrator can switch off.
 *
 * <p>It is abstract because the system never creates a "plain user" — the role column in
 * {@code users.csv} always names a concrete type, and that type is what carries the
 * role-specific fields (programme, mentor subjects, staff title).
 *
 * <p>Only the password <em>salt</em> and <em>hash</em> are stored. There is no
 * {@code password} field anywhere in the model, so a plaintext password cannot leak
 * through a getter, a {@code toString()} or a CSV writer even by mistake.
 */
public abstract class User {

    private final String id;
    /*
     * Name and address change after construction: a person may correct their own contact
     * details (FR-05), and only those. The id, username and role are what the rest of the
     * store joins on, so they are identity and stay fixed — see updateContact below.
     */
    private String fullName;
    private final String username;
    private String email;
    /*
     * The password pair is the other mutable part. It has to be replaced *on this object*,
     * because a session or a screen already holds a reference to it. A new object in the
     * store would leave the old one live, and the next save would put the old hash back.
     */
    private String passwordSalt;
    private String passwordHash;
    private final UserRole role;
    private final LocalDate createdAt;

    /** Mutable: an administrator deactivates and reactivates accounts (FR-11). */
    private boolean active;

    protected User(String id,
                   String fullName,
                   String username,
                   String email,
                   String passwordSalt,
                   String passwordHash,
                   UserRole role,
                   boolean active,
                   LocalDate createdAt) {
        this.id = ModelChecks.requireText(id, "id");
        this.fullName = ModelChecks.requireText(fullName, "fullName");
        this.username = ModelChecks.requireText(username, "username");
        this.email = ModelChecks.requireText(email, "email");
        this.passwordSalt = ModelChecks.requireText(passwordSalt, "passwordSalt");
        this.passwordHash = ModelChecks.requireText(passwordHash, "passwordHash");
        this.role = Objects.requireNonNull(role, "role");
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /**
     * The human-readable name of this account type, shown in the navigation bar and the
     * admin user table. Declared here so every subclass must provide one; the enum
     * constant {@code PEER_MENTOR} is not something to show a person.
     */
    public abstract String roleLabel();

    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    /**
     * Replaces the two fields a person may change about themselves (FR-05).
     *
     * <p>Deliberately not a general setter: it takes both values together so it cannot be
     * used to leave one of them blank, and it does not touch the username, the role or the
     * registration date — those are what the CSV and the screens identify the account by.
     *
     * @throws IllegalArgumentException if either value is null or blank
     */
    public void updateContact(String newFullName, String newEmail) {
        this.fullName = ModelChecks.requireText(newFullName, "fullName");
        this.email = ModelChecks.requireText(newEmail, "email");
    }

    /**
     * Replaces this account's stored credentials.
     *
     * <p>Called by {@code AuthService} after it has checked the old password and derived the
     * new pair; it is not a setter for callers to reach for, which is why it takes both
     * values and validates them together. Neither value may be blank: a user with an empty
     * hash could never sign in, and would look like a corrupt row in the file.
     *
     * @throws IllegalArgumentException if either value is null or blank
     */
    public void changePassword(String newSalt, String newHash) {
        this.passwordSalt = ModelChecks.requireText(newSalt, "passwordSalt");
        this.passwordHash = ModelChecks.requireText(newHash, "passwordHash");
    }

    /**
     * Deliberately omits the salt and hash: two users' objects printed to a log must not
     * expose the material used to crack their passwords.
     */
    @Override
    public String toString() {
        return roleLabel() + "{" + id + ", " + username + ", active=" + active + "}";
    }
}

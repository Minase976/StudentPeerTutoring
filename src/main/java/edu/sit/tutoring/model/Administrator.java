package edu.sit.tutoring.model;

import java.time.LocalDate;

import edu.sit.tutoring.model.enums.UserRole;

/**
 * An administrator account: it maintains the subject catalogue, the spaces and the user
 * list. The only extra field is the staff title shown in the admin user table.
 */
public final class Administrator extends User {

    private final String staffTitle;

    public Administrator(String id,
                         String fullName,
                         String username,
                         String email,
                         String passwordSalt,
                         String passwordHash,
                         boolean active,
                         LocalDate createdAt,
                         String staffTitle) {
        super(id, fullName, username, email, passwordSalt, passwordHash,
                UserRole.ADMINISTRATOR, active, createdAt);
        // A title is informational, so an empty one is stored as "" instead of failing the
        // account: the admin's job is to manage data, not to fill in a job title.
        this.staffTitle = staffTitle == null ? "" : staffTitle;
    }

    @Override
    public String roleLabel() {
        return "Administrator";
    }

    public String getStaffTitle() {
        return staffTitle;
    }
}

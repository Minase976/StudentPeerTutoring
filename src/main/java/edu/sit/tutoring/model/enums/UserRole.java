package edu.sit.tutoring.model.enums;

/**
 * The three account types the system recognises (blueprint A15: a peer mentor is its
 * own account type, not a flag on a student).
 *
 * <p>The constant names are also the values written into {@code users.csv}, so renaming
 * one is a data migration, not just a refactor.
 */
public enum UserRole {
    STUDENT,
    PEER_MENTOR,
    ADMINISTRATOR
}

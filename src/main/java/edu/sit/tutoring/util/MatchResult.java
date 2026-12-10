package edu.sit.tutoring.util;

import java.util.Objects;

import edu.sit.tutoring.model.enums.UserRole;

/**
 * One row of a match search: who matched, how strongly, and why.
 *
 * <p>The reason is part of the result, not something the screen invents. A student who is
 * shown "Teaches CS102 · Monday 09:00–17:00 covers 10:00–11:00" can judge the suggestion;
 * a bare score cannot be judged by anyone, which makes it impossible to defend in a viva.
 */
public record MatchResult(String userId,
                          String fullName,
                          UserRole role,
                          int score,
                          String reason) {

    public MatchResult {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(fullName, "fullName");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(reason, "reason");
    }
}

package edu.sit.tutoring.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import edu.sit.tutoring.model.enums.UserRole;

/**
 * A peer mentor account: the subjects they can mentor (FR-08) and the weekly windows in
 * which they are available (FR-09).
 *
 * <p>Availability belongs to the mentor, so it is a {@code List<AvailabilitySlot>} field
 * here rather than something the matching service invents on the fly. Each slot's
 * {@code ownerType} is {@code USER} and {@code ownerId} is this mentor's id; the service
 * enforces that, not this class.
 */
public final class PeerMentor extends User {

    private final Set<String> mentorSubjects = new LinkedHashSet<>();
    private final List<AvailabilitySlot> availability = new ArrayList<>();

    public PeerMentor(String id,
                      String fullName,
                      String username,
                      String email,
                      String passwordSalt,
                      String passwordHash,
                      boolean active,
                      LocalDate createdAt,
                      Collection<String> mentorSubjects,
                      Collection<AvailabilitySlot> availability) {
        super(id, fullName, username, email, passwordSalt, passwordHash,
                UserRole.PEER_MENTOR, active, createdAt);
        if (mentorSubjects != null) {
            for (String code : mentorSubjects) {
                this.mentorSubjects.add(ModelChecks.requireText(code, "mentorSubjects entry"));
            }
        }
        if (availability != null) {
            for (AvailabilitySlot slot : availability) {
                this.availability.add(Objects.requireNonNull(slot, "availability entry"));
            }
        }
    }

    @Override
    public String roleLabel() {
        return "Peer mentor";
    }

    public Set<String> getMentorSubjects() {
        return Collections.unmodifiableSet(mentorSubjects);
    }

    /** A read-only view keeps callers from adding a slot the service never validated. */
    public List<AvailabilitySlot> getAvailability() {
        return Collections.unmodifiableList(availability);
    }

    public void addMentorSubject(String subjectCode) {
        mentorSubjects.add(ModelChecks.requireText(subjectCode, "subjectCode"));
    }

    public void removeMentorSubject(String subjectCode) {
        mentorSubjects.remove(subjectCode);
    }

    public void addAvailability(AvailabilitySlot slot) {
        availability.add(Objects.requireNonNull(slot, "slot"));
    }

    public void removeAvailability(AvailabilitySlot slot) {
        availability.remove(slot);
    }
}

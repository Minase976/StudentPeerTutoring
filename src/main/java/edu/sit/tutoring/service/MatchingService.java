package edu.sit.tutoring.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.PeerMentor;
import edu.sit.tutoring.model.Student;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.util.InputValidator;
import edu.sit.tutoring.util.MatchResult;

/**
 * "Who can help me with this subject, at this time?" (FR-15, FR-16).
 *
 * <p>The result is ordered by an explicit score, so the same question gives the same answer
 * twice — which is the whole of the done-criterion. Ties are broken by id, never by
 * insertion order, because insertion order is whatever the CSV happened to hold.
 *
 * <p>Scoring for a mentor search:
 * <pre>
 *   subject in the mentor's list          required   (+3 points)
 *   a window on the asked day             required   (+2 points)
 *   that window starts at or before the asked start  (+1 point)
 * </pre>
 * The two bonuses are not decoration: a mentor free on the asked day is a better answer than
 * one whose window merely contains the time by luck, and a window that starts earlier is
 * more likely to be a real, unhurried sitting.
 *
 * <p>Every candidate must also be active: a deactivated account cannot help, so ranking it
 * would only waste the student's attention.
 */
public final class MatchingService {

    private final DataManager manager;

    public MatchingService() {
        this(DataManager.getInstance());
    }

    public MatchingService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    /**
     * Mentors who teach the subject and are free in the window.
     *
     * @param day   the day the student wants; {@code null} means "any day"
     * @param start the window start; ignored when {@code day} is null
     * @param end   the window end; ignored when {@code day} is null
     */
    public List<MatchResult> findMatches(String subjectCode, DayOfWeek day,
                                         LocalTime start, LocalTime end) {
        String code = requireCatalogued(subjectCode);
        boolean windowed = day != null && start != null && end != null;

        List<MatchResult> matches = new ArrayList<>();
        for (User user : manager.getData().getUsers()) {
            if (!(user instanceof PeerMentor)) {
                continue;
            }
            PeerMentor mentor = (PeerMentor) user;
            if (!mentor.isActive()) {
                continue;
            }
            if (!teaches(mentor.getMentorSubjects(), code)) {
                continue;
            }

            int score = 3;
            String reason = "Teaches " + code;

            if (windowed) {
                AvailabilitySlot slot = coveringSlot(mentor.getAvailability(), day, start, end);
                if (slot == null) {
                    continue;   // covers the subject but not the time: not an answer
                }
                score += 2;
                if (!slot.getStart().isAfter(start)) {
                    score += 1;
                }
                reason = reason + " · " + MentorService.describe(slot)
                        + " covers " + hhmm(start) + "–" + hhmm(end);
            }

            matches.add(new MatchResult(mentor.getId(), mentor.getFullName(),
                    mentor.getRole(), score, reason));
        }

        return ranked(matches);
    }

    /**
     * Other students who can teach the subject (FR-16), ranked by how many subjects the two
     * accounts share, then by id.
     *
     * @param me the calling student, excluded from the results
     */
    public List<MatchResult> findPartnerMatches(User me, String subjectCode) {
        Objects.requireNonNull(me, "me");
        String code = requireCatalogued(subjectCode);

        List<MatchResult> matches = new ArrayList<>();
        for (User user : manager.getData().getUsers()) {
            if (!(user instanceof Student)) {
                continue;
            }
            Student student = (Student) user;
            if (student.getId().equals(me.getId()) || !student.isActive()) {
                continue;
            }
            if (!teaches(student.getTeachSubjects(), code)) {
                continue;
            }

            int shared = 0;
            if (me instanceof Student) {
                Student mine = (Student) me;
                for (String subject : mine.getTeachSubjects()) {
                    if (student.getTeachSubjects().contains(subject)) {
                        shared++;
                    }
                }
            }

            int score = 3 + shared;
            String reason = "Can teach " + code
                    + (shared == 0 ? "" : " · " + shared + " subject" + (shared == 1 ? "" : "s")
                            + " in common");
            matches.add(new MatchResult(student.getId(), student.getFullName(),
                    student.getRole(), score, reason));
        }

        return ranked(matches);
    }

    // ------------------------------------------------------------------ helpers

    /** Highest score first, then by id: a total order, so two runs agree exactly. */
    private static List<MatchResult> ranked(List<MatchResult> matches) {
        for (int i = 0; i < matches.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < matches.size(); j++) {
                if (comesFirst(matches.get(j), matches.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                MatchResult held = matches.get(i);
                matches.set(i, matches.get(first));
                matches.set(first, held);
            }
        }
        return List.copyOf(matches);
    }

    /** Higher score first; two equal scores fall back to the smaller user id. */
    private static boolean comesFirst(MatchResult left, MatchResult right) {
        if (left.score() != right.score()) {
            return left.score() > right.score();
        }
        return left.userId().compareTo(right.userId()) < 0;
    }

    private static boolean teaches(Set<String> subjects, String code) {
        for (String subject : subjects) {
            if (subject.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }

    private static AvailabilitySlot coveringSlot(List<AvailabilitySlot> slots, DayOfWeek day,
                                                 LocalTime start, LocalTime end) {
        for (AvailabilitySlot slot : slots) {
            if (slot.getDay() == day && slot.covers(start, end)) {
                return slot;
            }
        }
        return null;
    }

    private String requireCatalogued(String subjectCode) {
        String requested = InputValidator.requireText(subjectCode, "Choose a subject first.");
        for (edu.sit.tutoring.model.Subject subject : manager.getData().getSubjects()) {
            if (subject.getCode().equalsIgnoreCase(requested)) {
                return subject.getCode();
            }
        }
        throw new IllegalArgumentException("That subject is not in the catalogue yet.");
    }

    private static String hhmm(LocalTime time) {
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }
}

package edu.sit.tutoring.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.PeerMentor;

/**
 * The rules for a mentor's available times (FR-09).
 *
 * <p>The rule "no two of a mentor's slots may overlap" lives here rather than in
 * {@code PeerMentor} because it needs the mentor's <em>other</em> slots: the model would
 * have to search its own list, and {@code addAvailability} would then have two jobs
 * (store the slot, enforce the policy). The date arithmetic itself stays in
 * {@link AvailabilitySlot#overlaps(AvailabilitySlot)}, so the boundary behaviour is still
 * unit-tested without a service.
 *
 * <p>Adjacent windows are allowed: 09:00–10:00 and 10:00–11:00 are two sittings, not a
 * clash. {@code overlaps} uses half-open comparison, so this service only has to ask it.
 *
 * <p>No JavaFX and no file access here (architecture rule 2): a slot is saved by asking
 * {@link DataManager}, which owns the CSV. Since Day 8 every change is written before the
 * method returns, so the list on screen is the list on disk.
 */
public final class MentorService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final DataManager manager;

    public MentorService() {
        this(DataManager.getInstance());
    }

    /** Lets the profile tests point the service at a scratch folder. */
    public MentorService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    /**
     * Adds a weekly window to a mentor.
     *
     * @param mentor the owner; the slot must belong to this mentor's id
     * @param slot   the window to add
     * @throws IllegalArgumentException if the slot belongs to someone else, duplicates an
     *                                  existing slot, or overlaps one — the message is
     *                                  written for the user, because the editor shows it
     */
    public void addSlot(PeerMentor mentor, AvailabilitySlot slot) {
        Objects.requireNonNull(mentor, "mentor");
        Objects.requireNonNull(slot, "slot");

        if (!slot.isOwnedBy(AvailabilitySlot.OWNER_USER, mentor.getId())) {
            throw new IllegalArgumentException(
                    "This window belongs to another owner (" + slot.getOwnerType()
                            + ":" + slot.getOwnerId() + ").");
        }

        for (AvailabilitySlot existing : mentor.getAvailability()) {
            // "Already there" is decided on the window, not on the id: a second slot with the
            // same day and times is a duplicate even though its id is new, and "overlaps"
            // would technically be true but reads worse in the editor.
            if (sameWindow(existing, slot)) {
                throw new IllegalArgumentException(
                        "That window is already in your availability.");
            }
            if (existing.overlaps(slot)) {
                throw new IllegalArgumentException(
                        "This window overlaps " + describe(existing)
                                + ". Adjust the times so the two do not share a minute.");
            }
        }

        mentor.addAvailability(slot);
        manager.saveAvailability();
    }

    /**
     * Adds a window from the three values a form collects, giving it the next slot id.
     *
     * <p>The screen must not ask {@link DataManager} for an id itself (architecture rule 1),
     * so the service is where an id is issued and used.
     */
    public AvailabilitySlot addSlot(PeerMentor mentor, DayOfWeek day, LocalTime start, LocalTime end) {
        Objects.requireNonNull(mentor, "mentor");
        AvailabilitySlot slot = newSlot(manager.nextId(DataManager.ID_SLOT),
                mentor.getId(), day, start, end);
        addSlot(mentor, slot);
        return slot;
    }

    /**
     * Removes a slot the mentor owns.
     *
     * @return true when the slot was there; false keeps the caller honest instead of
     *         implying a removal that never happened
     */
    public boolean removeSlot(PeerMentor mentor, AvailabilitySlot slot) {
        Objects.requireNonNull(mentor, "mentor");
        Objects.requireNonNull(slot, "slot");
        // PeerMentor.removeAvailability is void, so ask whether the slot is there first;
        // otherwise a second remove would look like a successful one.
        if (!mentor.getAvailability().contains(slot)) {
            return false;
        }
        mentor.removeAvailability(slot);
        manager.saveAvailability();
        return true;
    }

    /** A sorted copy: the UI shows Monday first regardless of the order slots were added. */
    public List<AvailabilitySlot> listSlots(PeerMentor mentor) {
        Objects.requireNonNull(mentor, "mentor");
        List<AvailabilitySlot> sorted = new ArrayList<>(mentor.getAvailability());
        for (int i = 0; i < sorted.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < sorted.size(); j++) {
                if (comesBefore(sorted.get(j), sorted.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                AvailabilitySlot held = sorted.get(i);
                sorted.set(i, sorted.get(first));
                sorted.set(first, held);
            }
        }
        return List.copyOf(sorted);
    }

    /** Earlier in the week first; on the same day the earlier start first. */
    private static boolean comesBefore(AvailabilitySlot left, AvailabilitySlot right) {
        if (left.getDay() != right.getDay()) {
            return left.getDay().ordinal() < right.getDay().ordinal();
        }
        return left.getStart().isBefore(right.getStart());
    }

    /** Reads a window the way the user typed it: "Monday 09:00–10:00". */
    public static String describe(AvailabilitySlot slot) {
        Objects.requireNonNull(slot, "slot");
        return titleCase(slot.getDay()) + " "
                + slot.getStart().format(TIME) + "–" + slot.getEnd().format(TIME);
    }

    private static boolean sameWindow(AvailabilitySlot first, AvailabilitySlot second) {
        return first.getDay() == second.getDay()
                && first.getStart().equals(second.getStart())
                && first.getEnd().equals(second.getEnd());
    }

    private static String titleCase(DayOfWeek day) {
        String lower = day.name().toLowerCase();
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** Convenience for callers that already have the three fields, e.g. a form. */
    public static AvailabilitySlot newSlot(String id, String mentorId,
                                           DayOfWeek day, LocalTime start, LocalTime end) {
        return new AvailabilitySlot(id, AvailabilitySlot.OWNER_USER, mentorId, day, start, end);
    }
}

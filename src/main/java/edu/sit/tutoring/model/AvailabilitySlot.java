package edu.sit.tutoring.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * A repeating weekly window, used both for a mentor's available times and for a space's
 * bookable times.
 *
 * <p>One class serves both owners because the columns are identical; {@link #getOwnerType()}
 * says which kind of row it is. {@code id} is the slot's own key, {@code ownerId} is the
 * user or space it belongs to.
 *
 * <p>The overlap rule lives here, in the model, because it is pure date/time arithmetic:
 * it needs no store, no service and no window, which is exactly why it can be unit-tested
 * on Day 3 (blueprint risk R5). The classic mistake is treating 09:00–10:00 and
 * 10:00–11:00 as overlapping; they are adjacent, not overlapping, and the half-open
 * comparison below gets that right.
 */
public final class AvailabilitySlot {

    /** {@link #getOwnerType()} value for a mentor's availability. */
    public static final String OWNER_USER = "USER";
    /** {@link #getOwnerType()} value for a space's bookable hours. */
    public static final String OWNER_SPACE = "SPACE";

    private final String id;
    private final String ownerType;
    private final String ownerId;
    private final DayOfWeek day;
    private final LocalTime start;
    private final LocalTime end;

    public AvailabilitySlot(String id,
                            String ownerType,
                            String ownerId,
                            DayOfWeek day,
                            LocalTime start,
                            LocalTime end) {
        this.id = ModelChecks.requireText(id, "id");
        this.ownerType = requireOwnerType(ownerType);
        this.ownerId = ModelChecks.requireText(ownerId, "ownerId");
        this.day = Objects.requireNonNull(day, "day");
        this.start = Objects.requireNonNull(start, "start");
        this.end = Objects.requireNonNull(end, "end");

        // A window that ends before it starts has no definition of "overlap", so it is
        // rejected at construction rather than producing wrong booking answers later.
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException(
                    "start " + start + " must be before end " + end);
        }
    }

    public String getId() {
        return id;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public DayOfWeek getDay() {
        return day;
    }

    public LocalTime getStart() {
        return start;
    }

    public LocalTime getEnd() {
        return end;
    }

    /**
     * True when the two windows share more than an instant.
     *
     * <p>The comparison is half-open, {@code [start, end)}: a window overlaps another when
     * it starts strictly before the other ends <em>and</em> ends strictly after the other
     * starts. Using {@code <=} or {@code >=} here would reject back-to-back bookings, which
     * is the bug the five boundary tests exist to catch.
     *
     * @param other the window to compare with; must not be null
     */
    public boolean overlaps(AvailabilitySlot other) {
        Objects.requireNonNull(other, "other");
        return day == other.day
                && start.isBefore(other.end)
                && end.isAfter(other.start);
    }

    /**
     * True when this window fully contains {@code from}–{@code to}, used to answer
     * "is the space open for this whole booking?".
     */
    public boolean covers(LocalTime from, LocalTime to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return !from.isBefore(start) && !to.isAfter(end);
    }

    /** Convenience for callers that have a concrete date and want its weekday. */
    public boolean isOn(LocalDate date) {
        Objects.requireNonNull(date, "date");
        return day == date.getDayOfWeek();
    }

    public boolean isOwnedBy(String type, String owner) {
        return ownerType.equals(type) && ownerId.equals(owner);
    }

    /**
     * All fields take part, including the id: two rows are the same stored slot only when
     * they are the same row. Tests use this to compare a rebuilt slot with its original.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AvailabilitySlot)) {
            return false;
        }
        AvailabilitySlot slot = (AvailabilitySlot) other;
        return id.equals(slot.id)
                && ownerType.equals(slot.ownerType)
                && ownerId.equals(slot.ownerId)
                && day == slot.day
                && start.equals(slot.start)
                && end.equals(slot.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, ownerType, ownerId, day, start, end);
    }

    @Override
    public String toString() {
        return id + " " + ownerType + ":" + ownerId + " " + day
                + " " + start + "-" + end;
    }

    private static String requireOwnerType(String value) {
        if (OWNER_USER.equals(value) || OWNER_SPACE.equals(value)) {
            return value;
        }
        throw new IllegalArgumentException(
                "ownerType must be " + OWNER_USER + " or " + OWNER_SPACE + ", was " + value);
    }
}

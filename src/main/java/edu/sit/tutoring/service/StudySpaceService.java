package edu.sit.tutoring.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.enums.SpaceType;
import edu.sit.tutoring.util.InputValidator;

/**
 * Spaces and their bookable windows (FR-12–FR-14).
 *
 * <p>Three rules carry this class. A space seats at least two, because a study pair needs
 * two seats. A space that a reservation points at is never deleted, only deactivated, so
 * history keeps naming a room that existed. And a window that an active reservation uses is
 * never removed, because the booking would silently become a booking of nothing.
 *
 * <p>A window is weekly ({@link AvailabilitySlot}), so the bulk action over a date range
 * creates one window per weekday in that range, not one per date: a Monday-to-Friday week
 * produces five windows, which is exactly what a week of opening hours is.
 */
public final class StudySpaceService {

    /** A tutoring pair needs two seats; one seat is a desk, not a study space (FR-12). */
    public static final int MIN_CAPACITY = 2;

    private final DataManager manager;

    public StudySpaceService() {
        this(DataManager.getInstance());
    }

    public StudySpaceService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    // ------------------------------------------------------------------ spaces

    /** Every space, active or retired: the admin list has to be able to reactivate one. */
    public List<StudySpace> listSpaces() {
        List<StudySpace> spaces = new ArrayList<>(manager.getData().getSpaces());
        for (int i = 0; i < spaces.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < spaces.size(); j++) {
                if (spaces.get(j).getName().compareTo(spaces.get(first).getName()) < 0) {
                    first = j;
                }
            }
            if (first != i) {
                StudySpace held = spaces.get(i);
                spaces.set(i, spaces.get(first));
                spaces.set(first, held);
            }
        }
        return List.copyOf(spaces);
    }

    public StudySpace createSpace(String name, String location, int capacity, SpaceType type) {
        StudySpace space = new StudySpace(
                manager.nextId(DataManager.ID_SPACE),
                InputValidator.requireText(name, "Enter the space name."),
                InputValidator.requireText(location, "Enter where the space is."),
                requireCapacity(capacity),
                Objects.requireNonNull(type, "type"),
                true,
                null);

        manager.getData().addSpace(space);
        manager.saveSpaces();
        return space;
    }

    public StudySpace updateSpace(StudySpace space, String name, String location,
                                  int capacity, SpaceType type) {
        StudySpace stored = requireStored(space);
        stored.updateDetails(
                InputValidator.requireText(name, "Enter the space name."),
                InputValidator.requireText(location, "Enter where the space is."),
                requireCapacity(capacity),
                Objects.requireNonNull(type, "type"));
        manager.saveSpaces();
        return stored;
    }

    /** Soft delete (FR-13): the row stays so old reservations keep pointing at a real room. */
    public StudySpace setActive(StudySpace space, boolean active) {
        StudySpace stored = requireStored(space);
        stored.setActive(active);
        manager.saveSpaces();
        return stored;
    }

    /**
     * Removes a space that nothing refers to.
     *
     * @throws IllegalArgumentException if any reservation, active or cancelled, names it —
     *                                  a cancelled booking is still history
     */
    public void removeSpace(StudySpace space) {
        StudySpace stored = requireStored(space);
        for (Reservation reservation : manager.getData().getReservations()) {
            if (reservation.getSpaceId().equals(stored.getId())) {
                throw new IllegalArgumentException(
                        "Reservation " + reservation.getId() + " uses this space. Deactivate it "
                                + "instead of deleting it.");
            }
        }

        manager.getData().removeSpace(stored);
        manager.saveSpaces();
        manager.saveAvailability();
    }

    // ------------------------------------------------------------------ windows (FR-14)

    public List<AvailabilitySlot> listSlotsFor(StudySpace space) {
        Objects.requireNonNull(space, "space");
        List<AvailabilitySlot> slots = new ArrayList<>(space.getSlots());
        for (int i = 0; i < slots.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < slots.size(); j++) {
                if (comesBefore(slots.get(j), slots.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                AvailabilitySlot held = slots.get(i);
                slots.set(i, slots.get(first));
                slots.set(first, held);
            }
        }
        return List.copyOf(slots);
    }

    /**
     * Opens a weekly window for a space.
     *
     * @throws IllegalArgumentException if the times are not a usable window, or it duplicates
     *                                  or overlaps one this space already has
     */
    public AvailabilitySlot addSlot(StudySpace space, DayOfWeek day, LocalTime start, LocalTime end) {
        Objects.requireNonNull(day, "day");
        requireUsableWindow(start, end);
        StudySpace stored = requireStored(space);

        requireFree(stored, day, start, end);

        AvailabilitySlot slot = new AvailabilitySlot(manager.nextId(DataManager.ID_SLOT),
                AvailabilitySlot.OWNER_SPACE, stored.getId(), day, start, end);
        stored.addSlot(slot);
        manager.saveAvailability();
        return slot;
    }

    /**
     * Removes a window the space owns.
     *
     * @return false when the window was not there, so the caller does not imply a removal
     * @throws IllegalArgumentException if an active reservation is booked inside it
     */
    public boolean removeSlot(StudySpace space, AvailabilitySlot slot) {
        StudySpace stored = requireStored(space);
        Objects.requireNonNull(slot, "slot");

        if (!stored.getSlots().contains(slot)) {
            return false;
        }
        requireUnused(stored, slot);

        stored.removeSlot(slot);
        manager.saveAvailability();
        return true;
    }

    /**
     * Spaces that could be booked for this window (FR-23): active, big enough, open then,
     * and not already booked.
     *
     * <p>Ordered by capacity then id so the smallest room that fits comes first — a pair in
     * a forty-seat lecture hall is a waste an administrator would rather not see.
     */
    public List<StudySpace> findAvailable(LocalDate date, LocalTime start, LocalTime end,
                                          int minCapacity) {
        Objects.requireNonNull(date, "date");
        requireUsableWindow(start, end);

        int seats = Math.max(MIN_CAPACITY, minCapacity);
        List<StudySpace> available = new ArrayList<>();
        for (StudySpace space : manager.getData().getSpaces()) {
            if (!space.isActive() || space.getCapacity() < seats) {
                continue;
            }
            if (!space.hasSlotCovering(date, start, end)) {
                continue;
            }
            boolean taken = false;
            for (Reservation reservation : manager.getData().getReservations()) {
                if (reservation.isActive()
                        && reservation.getSpaceId().equals(space.getId())
                        && reservation.clashesWith(date, start, end)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                available.add(space);
            }
        }

        for (int i = 0; i < available.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < available.size(); j++) {
                if (comesFirst(available.get(j), available.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                StudySpace held = available.get(i);
                available.set(i, available.get(first));
                available.set(first, held);
            }
        }
        return List.copyOf(available);
    }

    /**
     * Opens the same window for every weekday between two dates, once per weekday.
     *
     * <p>Existing windows are left alone rather than refused: an administrator asking for
     * "weekdays 09:00–17:00 for this week" twice should not get an error on the second try.
     *
     * @return how many windows were actually added, so the screen can say "5 added" or
     *         "nothing new"
     * @throws IllegalArgumentException if the range is reversed or the times are unusable
     */
    public int addWeekdaySlots(StudySpace space, LocalDate from, LocalDate to,
                               LocalTime start, LocalTime end) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        requireUsableWindow(start, end);

        if (from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "The first date must be on or before the last date.");
        }
        StudySpace stored = requireStored(space);

        Set<DayOfWeek> weekdays = new LinkedHashSet<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            if (!isWeekend(date.getDayOfWeek())) {
                weekdays.add(date.getDayOfWeek());
            }
        }

        int added = 0;
        for (DayOfWeek day : weekdays) {
            if (isFree(stored, day, start, end)) {
                stored.addSlot(new AvailabilitySlot(manager.nextId(DataManager.ID_SLOT),
                        AvailabilitySlot.OWNER_SPACE, stored.getId(), day, start, end));
                added++;
            }
        }

        if (added > 0) {
            manager.saveAvailability();
        }
        return added;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean isWeekend(DayOfWeek day) {
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    /** Earlier in the week first; on the same day the earlier start first. */
    private static boolean comesBefore(AvailabilitySlot left, AvailabilitySlot right) {
        if (left.getDay() != right.getDay()) {
            return left.getDay().ordinal() < right.getDay().ordinal();
        }
        return left.getStart().isBefore(right.getStart());
    }

    /** The smallest room first; two rooms of one size fall back to the smaller id. */
    private static boolean comesFirst(StudySpace left, StudySpace right) {
        if (left.getCapacity() != right.getCapacity()) {
            return left.getCapacity() < right.getCapacity();
        }
        return left.getId().compareTo(right.getId()) < 0;
    }

    private StudySpace requireStored(StudySpace space) {
        Objects.requireNonNull(space, "space");
        for (StudySpace stored : manager.getData().getSpaces()) {
            if (stored.getId().equals(space.getId())) {
                return stored;
            }
        }
        throw new IllegalArgumentException("That space is no longer in the list.");
    }

    private static int requireCapacity(int capacity) {
        if (capacity < MIN_CAPACITY) {
            throw new IllegalArgumentException(
                    "A study space needs at least " + MIN_CAPACITY + " seats.");
        }
        return capacity;
    }

    private static void requireUsableWindow(LocalTime start, LocalTime end) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("The end time must be after the start time.");
        }
    }

    private static void requireFree(StudySpace space, DayOfWeek day,
                                    LocalTime start, LocalTime end) {
        for (AvailabilitySlot existing : space.getSlots()) {
            if (existing.getDay() != day) {
                continue;
            }
            if (existing.getStart().equals(start) && existing.getEnd().equals(end)) {
                throw new IllegalArgumentException("That window is already open for this space.");
            }
            if (existing.getStart().isBefore(end) && existing.getEnd().isAfter(start)) {
                throw new IllegalArgumentException("This window overlaps "
                        + MentorService.describe(existing)
                        + ". Adjust the times so the two do not share a minute.");
            }
        }
    }

    private static boolean isFree(StudySpace space, DayOfWeek day,
                                  LocalTime start, LocalTime end) {
        for (AvailabilitySlot existing : space.getSlots()) {
            if (existing.getDay() == day
                    && existing.getStart().isBefore(end) && existing.getEnd().isAfter(start)) {
                return false;
            }
        }
        return true;
    }

    private void requireUnused(StudySpace space, AvailabilitySlot slot) {
        for (Reservation reservation : manager.getData().getReservations()) {
            if (!reservation.isActive()
                    || !reservation.getSpaceId().equals(space.getId())
                    || reservation.getDate().getDayOfWeek() != slot.getDay()) {
                continue;
            }
            if (slot.covers(reservation.getStart(), reservation.getEnd())) {
                throw new IllegalArgumentException(
                        "Reservation " + reservation.getId() + " is booked in this window. "
                                + "Cancel it before removing the window.");
            }
        }
    }
}

package edu.sit.tutoring.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.TutoringRequest;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.RequestStatus;
import edu.sit.tutoring.model.enums.ReservationStatus;
import edu.sit.tutoring.util.DoubleBookingException;
import edu.sit.tutoring.util.InputValidator;
import edu.sit.tutoring.util.SpaceFullException;

/**
 * Booking a space for an accepted partnership (FR-24, FR-25).
 *
 * <p>Four preconditions, all checked here and nowhere else:
 * <ol>
 *   <li>the request exists, is {@code ACCEPTED}, and the caller is one of its two people;</li>
 *   <li>the space exists, is active and seats at least two;</li>
 *   <li>one of the space's weekly windows covers the whole window (D10 is the only source
 *       of "when is this room open?");</li>
 *   <li>no {@code ACTIVE} reservation of that space overlaps the window.</li>
 * </ol>
 *
 * <p>The overlap test is half-open — 09:00–10:00 followed by 10:00–11:00 is fine — because
 * back-to-back sittings are the normal case, not a clash. The comparison itself is
 * {@link Reservation#clashesWith}, so the boundary behaviour is unit-tested on the model.
 *
 * <p>Cancelling keeps the row and only flips the status, which is what makes the booking
 * window free again: {@link #isAvailable} looks at {@code ACTIVE} rows only.
 */
public final class ReservationService {

    private final DataManager manager;
    private final Clock clock;

    public ReservationService() {
        this(DataManager.getInstance(), Clock.systemDefaultZone());
    }

    public ReservationService(DataManager manager) {
        this(manager, Clock.systemDefaultZone());
    }

    public ReservationService(DataManager manager, Clock clock) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ------------------------------------------------------------------ book (FR-24)

    public Reservation createReservation(User caller, String requestId, String spaceId,
                                         LocalDate date, LocalTime start, LocalTime end) {
        Objects.requireNonNull(caller, "caller");
        TutoringRequest request = requireAcceptedRequest(requestId, caller);
        StudySpace space = requireBookableSpace(spaceId);

        InputValidator.requireDate(date);
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("The end time must be after the start time.");
        }

        if (!space.hasSlotCovering(date, start, end)) {
            throw new IllegalArgumentException("That space is not open for the whole of "
                    + date.getDayOfWeek().toString().toLowerCase() + " " + hhmm(start) + "–" + hhmm(end) + ".");
        }

        requireFree(space, date, start, end);

        Reservation reservation = new Reservation(manager.nextId(DataManager.ID_RESERVATION),
                request.getId(), space.getId(), caller.getId(), date, start, end,
                ReservationStatus.ACTIVE, today());
        manager.getData().addReservation(reservation);
        manager.saveReservations();
        return reservation;
    }

    /**
     * Cancels one of the caller's own bookings (FR-25).
     *
     * @throws IllegalArgumentException if the row is not there, is already cancelled, or
     *                                  belongs to somebody else
     */
    public Reservation cancel(String reservationId, User caller) {
        Objects.requireNonNull(caller, "caller");
        Reservation reservation = requireReservation(reservationId);

        if (!reservation.getReservedById().equals(caller.getId())) {
            throw new IllegalArgumentException("Only the person who booked a space can cancel it.");
        }
        if (!reservation.isActive()) {
            throw new IllegalArgumentException("That reservation is already cancelled.");
        }

        reservation.cancel();
        manager.saveReservations();
        return reservation;
    }

    // ------------------------------------------------------------------ reads

    /**
     * True when the space could be booked for this window: open, big enough, and not taken.
     *
     * <p>A candidate row in the search result must agree with this method for every row —
     * that is the D15 done-criterion, and keeping the predicate in one place is how it stays
     * true.
     */
    public boolean isAvailable(String spaceId, LocalDate date, LocalTime start, LocalTime end) {
        StudySpace space = findSpace(spaceId);
        if (space == null || !space.isActive() || space.getCapacity() < StudySpaceService.MIN_CAPACITY) {
            return false;
        }
        if (!space.hasSlotCovering(date, start, end)) {
            return false;
        }
        for (Reservation reservation : manager.getData().getReservations()) {
            if (reservation.isActive()
                    && reservation.getSpaceId().equals(spaceId)
                    && reservation.clashesWith(date, start, end)) {
                return false;
            }
        }
        return true;
    }

    /** This user's bookings, newest date first; cancelled ones stay so history reads. */
    public List<Reservation> listForUser(String userId) {
        List<Reservation> mine = new ArrayList<>();
        for (Reservation reservation : manager.getData().getReservations()) {
            if (reservation.getReservedById().equals(userId)) {
                mine.add(reservation);
            }
        }
        sortNewestFirst(mine);
        return List.copyOf(mine);
    }

    /** Every booking, for the administrator's oversight table (FR-27). */
    public List<Reservation> listAll() {
        List<Reservation> all = new ArrayList<>(manager.getData().getReservations());
        sortNewestFirst(all);
        return List.copyOf(all);
    }

    public StudySpace findSpace(String spaceId) {
        if (spaceId == null) {
            return null;
        }
        for (StudySpace space : manager.getData().getSpaces()) {
            if (space.getId().equals(spaceId)) {
                return space;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    /** Later date first; two bookings on one day put the later start first. */
    private static void sortNewestFirst(List<Reservation> bookings) {
        for (int i = 0; i < bookings.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < bookings.size(); j++) {
                if (comesFirst(bookings.get(j), bookings.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                Reservation held = bookings.get(i);
                bookings.set(i, bookings.get(first));
                bookings.set(first, held);
            }
        }
    }

    private static boolean comesFirst(Reservation left, Reservation right) {
        if (!left.getDate().equals(right.getDate())) {
            return left.getDate().isAfter(right.getDate());
        }
        return left.getStart().isAfter(right.getStart());
    }

    private TutoringRequest requireAcceptedRequest(String requestId, User caller) {
        TutoringRequest request = null;
        for (TutoringRequest candidate : manager.getData().getRequests()) {
            if (candidate.getId().equals(requestId)) {
                request = candidate;
                break;
            }
        }
        if (request == null) {
            throw new IllegalArgumentException("That request is no longer in the list.");
        }
        if (!request.getStudentId().equals(caller.getId())
                && !request.getTargetId().equals(caller.getId())) {
            throw new IllegalArgumentException(
                    "You can only book a space for your own accepted request.");
        }
        if (request.getStatus() != RequestStatus.ACCEPTED) {
            throw new IllegalArgumentException(
                    "Only an accepted request can be booked. This one is "
                            + request.getStatus().name().toLowerCase() + ".");
        }
        return request;
    }

    private StudySpace requireBookableSpace(String spaceId) {
        StudySpace space = findSpace(spaceId);
        if (space == null) {
            throw new IllegalArgumentException("That space is no longer in the list.");
        }
        if (!space.isActive()) {
            throw new IllegalArgumentException(
                    "That space is not bookable right now. Ask an administrator.");
        }
        if (space.getCapacity() < StudySpaceService.MIN_CAPACITY) {
            throw new SpaceFullException(
                    "That space has fewer than " + StudySpaceService.MIN_CAPACITY
                            + " seats, so a study pair cannot use it.");
        }
        return space;
    }

    private void requireFree(StudySpace space, LocalDate date, LocalTime start, LocalTime end) {
        for (Reservation reservation : manager.getData().getReservations()) {
            if (reservation.isActive()
                    && reservation.getSpaceId().equals(space.getId())
                    && reservation.clashesWith(date, start, end)) {
                throw new DoubleBookingException(space.getName() + " is already booked from "
                        + hhmm(reservation.getStart()) + " to " + hhmm(reservation.getEnd())
                        + " on " + date + ". Choose another time or another space.");
            }
        }
    }

    private Reservation requireReservation(String reservationId) {
        for (Reservation reservation : manager.getData().getReservations()) {
            if (reservation.getId().equals(reservationId)) {
                return reservation;
            }
        }
        throw new IllegalArgumentException("That reservation is no longer in the list.");
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static String hhmm(LocalTime time) {
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }
}

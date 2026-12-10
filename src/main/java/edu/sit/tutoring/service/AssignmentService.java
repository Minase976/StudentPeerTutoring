package edu.sit.tutoring.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.TutoringRequest;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.util.SpaceFullException;

/**
 * Giving an accepted request a room (FR-26).
 *
 * <p>Two jobs, deliberately separate:
 * <ul>
 *   <li><b>suggest</b> answers "which space would work?" by taking the first free one in
 *       search order — smallest that fits, then by id, so the answer is reproducible;</li>
 *   <li><b>assign</b> books the space the person actually chose, including when that is not
 *       the suggestion.</li>
 * </ul>
 *
 * <p>A suggestion is advice, not a decision. The administrator may override it, and the
 * booking rules still apply to whatever they pick, because {@code assign} goes through
 * {@link ReservationService} rather than writing a row itself.
 *
 * <p>One request may hold at most one active booking. That is the difference between
 * assigning and re-assigning: the second attempt is refused with a sentence that names the
 * existing reservation, so the person can cancel it deliberately instead of ending up with
 * two rooms for one partnership.
 */
public final class AssignmentService {

    private final DataManager manager;
    private final ReservationService reservations;
    private final StudySpaceService spaces;

    public AssignmentService() {
        this(DataManager.getInstance());
    }

    public AssignmentService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.reservations = new ReservationService(manager);
        this.spaces = new StudySpaceService(manager);
    }

    /**
     * The first space that could be booked for this window.
     *
     * @throws SpaceFullException when nothing of the right size is free then
     */
    public StudySpace suggestSpace(String requestId, LocalDate date,
                                   LocalTime start, LocalTime end) {
        requireAcceptedRequest(requestId);

        List<StudySpace> free = spaces.findAvailable(date, start, end, StudySpaceService.MIN_CAPACITY);
        if (free.isEmpty()) {
            throw new SpaceFullException("No space of the right size is free on " + date
                    + " between " + hhmm(start) + " and " + hhmm(end)
                    + ". Try another time, or open more windows for a space.");
        }
        return free.get(0);
    }

    /**
     * Books a space for an accepted request.
     *
     * @param caller whoever is doing the assigning; must be one side of the request
     * @throws IllegalArgumentException if the request is unknown, not accepted, foreign, or
     *                                  already has an active booking
     */
    public Reservation assign(User caller, String requestId, String spaceId,
                              LocalDate date, LocalTime start, LocalTime end) {
        requireAcceptedRequest(requestId);

        for (Reservation existing : reservations.listAll()) {
            if (existing.isActive() && existing.getRequestId().equals(requestId)) {
                throw new IllegalArgumentException(
                        "This request already has a space: reservation " + existing.getId()
                                + ". Cancel it before assigning another.");
            }
        }

        return reservations.createReservation(caller, requestId, spaceId, date, start, end);
    }

    private TutoringRequest requireAcceptedRequest(String requestId) {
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
        if (request.getStatus() != edu.sit.tutoring.model.enums.RequestStatus.ACCEPTED) {
            throw new IllegalArgumentException(
                    "Only an accepted request can be assigned a space.");
        }
        return request;
    }

    private static String hhmm(LocalTime time) {
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }
}

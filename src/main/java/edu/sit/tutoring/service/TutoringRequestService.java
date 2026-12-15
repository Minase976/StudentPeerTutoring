package edu.sit.tutoring.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.TutoringRequest;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.RequestStatus;
import edu.sit.tutoring.util.InputValidator;

/**
 * The request lifecycle (FR-17–FR-21): a student asks, the recipient answers, the sender may
 * withdraw, and nothing else is possible.
 *
 * <p>This is a one-way state machine — {@code PENDING → ACCEPTED | REJECTED | CANCELLED} —
 * and the whole point of the class is that the illegal moves are refused with a sentence a
 * person can read, not that the legal ones work. A status that can go backwards makes the
 * pairing rules on Day 16 impossible to reason about.
 *
 * <p>Who may do what is decided here, not in the screen:
 * <ul>
 *   <li>only the recipient accepts or rejects (FR-18);</li>
 *   <li>only the sender cancels (FR-20);</li>
 *   <li>only a {@code PENDING} request can move at all.</li>
 * </ul>
 *
 * <p>The clock is injectable so a test can assert the answer date without waiting for
 * tomorrow, and so "responded today" is one definition rather than {@code LocalDate.now()}
 * scattered through the code.
 */
public final class TutoringRequestService {

    /** Long enough for a real message, short enough to stay one CSV cell. */
    private static final int MAX_MESSAGE_LENGTH = 300;

    private final DataManager manager;
    private final Clock clock;

    public TutoringRequestService() {
        this(DataManager.getInstance(), Clock.systemDefaultZone());
    }

    public TutoringRequestService(DataManager manager) {
        this(manager, Clock.systemDefaultZone());
    }

    public TutoringRequestService(DataManager manager, Clock clock) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ------------------------------------------------------------------ create (FR-17)

    /**
     * Sends a request.
     *
     * @param sender  the account asking for help
     * @param target  the person being asked; must be active and must not be the sender
     * @param message what the sender wants help with; may be blank, up to 300 characters
     * @throws IllegalArgumentException if the pair, subject or message is not usable, or the
     *                                  same request is already pending
     */
    public TutoringRequest createRequest(User sender, User target, String subjectCode, String message) {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(target, "target");

        if (sender.getId().equals(target.getId())) {
            throw new IllegalArgumentException("You cannot send a request to yourself.");
        }
        if (!target.isActive()) {
            throw new IllegalArgumentException(
                    "That account is deactivated, so it cannot receive requests.");
        }

        String code = requireCatalogued(subjectCode);
        String text = requireMessage(message);

        for (TutoringRequest existing : manager.getData().getRequests()) {
            // One open question at a time per pair and subject; sending three copies of the
            // same request is a way to nag, not a feature.
            if (existing.isPending()
                    && existing.getStudentId().equals(sender.getId())
                    && existing.getTargetId().equals(target.getId())
                    && existing.getSubjectCode().equalsIgnoreCase(code)) {
                throw new IllegalArgumentException(
                        "You already have a pending request to " + target.getFullName()
                                + " about " + code + ".");
            }
        }

        TutoringRequest request = new TutoringRequest(manager.nextId(DataManager.ID_REQUEST),
                sender.getId(), target.getId(), code, text, RequestStatus.PENDING,
                today(), null);

        manager.getData().addRequest(request);
        manager.saveRequests();
        return request;
    }

    // ------------------------------------------------------------------ transitions

    /** @throws IllegalArgumentException if the caller is not the recipient or it is not pending */
    public TutoringRequest accept(String requestId, User recipient) {
        return respond(requestId, recipient, RequestStatus.ACCEPTED);
    }

    /** @throws IllegalArgumentException if the caller is not the recipient or it is not pending */
    public TutoringRequest reject(String requestId, User recipient) {
        return respond(requestId, recipient, RequestStatus.REJECTED);
    }

    /**
     * The sender withdraws their own request.
     *
     * @throws IllegalArgumentException if the caller is not the sender or it is not pending
     */
    public TutoringRequest cancel(String requestId, User sender) {
        TutoringRequest request = require(requestId);
        Objects.requireNonNull(sender, "sender");

        if (!request.getStudentId().equals(sender.getId())) {
            throw new IllegalArgumentException("Only the person who sent a request can cancel it.");
        }
        requirePending(request, "cancel");

        request.cancel(today());
        manager.saveRequests();
        return request;
    }

    private TutoringRequest respond(String requestId, User recipient, RequestStatus answer) {
        TutoringRequest request = require(requestId);
        Objects.requireNonNull(recipient, "recipient");

        if (!request.getTargetId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "Only the person the request was sent to can answer it.");
        }
        requirePending(request, answer == RequestStatus.ACCEPTED ? "accept" : "reject");

        request.respond(answer, today());
        manager.saveRequests();
        return request;
    }

    // ------------------------------------------------------------------ reads

    /** Requests this user sent, newest first. */
    public List<TutoringRequest> listSent(String userId) {
        List<TutoringRequest> mine = new ArrayList<>();
        for (TutoringRequest request : manager.getData().getRequests()) {
            if (request.getStudentId().equals(userId)) {
                mine.add(request);
            }
        }
        return sorted(mine);
    }

    /** Requests this user received, newest first; the answerable ones are the pending ones. */
    public List<TutoringRequest> listReceived(String userId) {
        List<TutoringRequest> mine = new ArrayList<>();
        for (TutoringRequest request : manager.getData().getRequests()) {
            if (request.getTargetId().equals(userId)) {
                mine.add(request);
            }
        }
        return sorted(mine);
    }

    /**
     * Every request this user is part of, in either direction (FR-21 history): the accepted
     * and rejected ones are the study-partnership history the report asks about.
     */
    public List<TutoringRequest> requestsFor(String userId) {
        List<TutoringRequest> mine = new ArrayList<>();
        for (TutoringRequest request : manager.getData().getRequests()) {
            if (request.getStudentId().equals(userId) || request.getTargetId().equals(userId)) {
                mine.add(request);
            }
        }
        return sorted(mine);
    }

    /**
     * The account behind an id, for a screen that holds rows rather than objects.
     *
     * <p>It is a read, not a rule: nothing here changes state, and the controller still gets
     * a {@link User} it can hand back to a service.
     */
    /** @return the account with this id, or {@code null} when there is none */
    public User findUser(String userId) {
        if (userId == null) {
            return null;
        }
        for (User user : manager.getData().getUsers()) {
            if (user.getId().equals(userId)) {
                return user;
            }
        }
        return null;
    }

    /** Display name for an id, falling back to the id so a deleted account still reads. */
    public String nameOf(String userId) {
        User user = findUser(userId);
        if (user == null) {
            return userId;
        }
        return user.getFullName();
    }

    /** @return the request with this id, or {@code null} when there is none */
    public TutoringRequest findById(String requestId) {
        if (requestId == null) {
            return null;
        }
        for (TutoringRequest request : manager.getData().getRequests()) {
            if (request.getId().equals(requestId)) {
                return request;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private TutoringRequest require(String requestId) {
        TutoringRequest request = findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("That request is no longer in the list.");
        }
        return request;
    }

    private static void requirePending(TutoringRequest request, String action) {
        if (!request.isPending()) {
            throw new IllegalArgumentException(
                    "This request is already " + request.getStatus().name().toLowerCase()
                            + ", so it cannot be " + action + "ed.");
        }
    }

    /** Newest first, and by id for two requests made on the same day, so order is stable. */
    private static List<TutoringRequest> sorted(List<TutoringRequest> requests) {
        for (int i = 0; i < requests.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < requests.size(); j++) {
                if (comesFirst(requests.get(j), requests.get(first))) {
                    first = j;
                }
            }
            if (first != i) {
                TutoringRequest held = requests.get(i);
                requests.set(i, requests.get(first));
                requests.set(first, held);
            }
        }
        return List.copyOf(requests);
    }

    private static boolean comesFirst(TutoringRequest left, TutoringRequest right) {
        if (!left.getCreatedAt().equals(right.getCreatedAt())) {
            return left.getCreatedAt().isAfter(right.getCreatedAt());
        }
        return left.getId().compareTo(right.getId()) > 0;
    }

    private String requireCatalogued(String subjectCode) {
        String requested = InputValidator.requireText(subjectCode, "Choose a subject first.");
        for (Subject subject : manager.getData().getSubjects()) {
            if (subject.getCode().equalsIgnoreCase(requested)) {
                return subject.getCode();
            }
        }
        throw new IllegalArgumentException(
                "That subject is not in the catalogue, so nobody can be asked about it.");
    }

    private static String requireMessage(String message) {
        String text = message == null ? "" : message.trim();
        if (text.length() > MAX_MESSAGE_LENGTH) {
            throw new IllegalArgumentException(
                    "Keep your message to " + MAX_MESSAGE_LENGTH + " characters or fewer.");
        }
        return text;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}

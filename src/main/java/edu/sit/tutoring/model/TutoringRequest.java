package edu.sit.tutoring.model;

import java.time.LocalDate;
import java.util.Objects;

import edu.sit.tutoring.model.enums.RequestStatus;

/**
 * A study or mentoring request sent from one user to another (FR-17…FR-20).
 *
 * <p>It stores user <em>ids</em>, not {@code User} objects, for the same reason the subject
 * sets store codes: the CSV row must survive a restart, and ids are what the file holds.
 *
 * <p>Changing the status is left to the request service; this class only guards its own
 * state so a request can never exist with a null status or an impossible date pair.
 */
public final class TutoringRequest {

    private final String id;
    private final String studentId;
    private final String targetId;
    private final String subjectCode;
    private final String message;
    private final LocalDate createdAt;

    private RequestStatus status;

    /** Null while the request is pending; set when the recipient answers. */
    private LocalDate respondedAt;

    public TutoringRequest(String id,
                           String studentId,
                           String targetId,
                           String subjectCode,
                           String message,
                           RequestStatus status,
                           LocalDate createdAt,
                           LocalDate respondedAt) {
        this.id = ModelChecks.requireText(id, "id");
        this.studentId = ModelChecks.requireText(studentId, "studentId");
        this.targetId = ModelChecks.requireText(targetId, "targetId");
        this.subjectCode = ModelChecks.requireText(subjectCode, "subjectCode");
        this.message = message == null ? "" : message;
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.respondedAt = respondedAt;
    }

    public String getId() {
        return id;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getTargetId() {
        return targetId;
    }

    public String getSubjectCode() {
        return subjectCode;
    }

    public String getMessage() {
        return message;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public LocalDate getRespondedAt() {
        return respondedAt;
    }

    public boolean isPending() {
        return status == RequestStatus.PENDING;
    }

    /**
     * Records the recipient's answer. Kept as one method so the status and the answer date
     * can never drift apart; who is allowed to call it is the service's decision (FR-18).
     */
    public void respond(RequestStatus answer, LocalDate when) {
        if (answer == RequestStatus.PENDING) {
            throw new IllegalArgumentException("A response cannot set the status back to PENDING");
        }
        this.status = Objects.requireNonNull(answer, "answer");
        this.respondedAt = Objects.requireNonNull(when, "when");
    }

    /** The sender withdraws their own request (FR-20); no recipient answer is involved. */
    public void cancel(LocalDate when) {
        this.status = RequestStatus.CANCELLED;
        this.respondedAt = Objects.requireNonNull(when, "when");
    }

    @Override
    public String toString() {
        return "TutoringRequest{" + id + ", " + studentId + " → " + targetId
                + ", " + subjectCode + ", " + status + "}";
    }
}

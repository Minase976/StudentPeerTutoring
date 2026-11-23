package edu.sit.tutoring.model;

/**
 * One entry in the subject catalogue, e.g. {@code CS102 — Databases}.
 *
 * <p>The code is the identity: users, requests and spaces all refer to a subject by its
 * code, so sessions can be filtered by subject without loading the whole catalogue again.
 */
public final class Subject {

    private final String code;
    private final String name;

    public Subject(String code, String name) {
        this.code = ModelChecks.requireText(code, "code");
        this.name = ModelChecks.requireText(name, "name");
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return code + " — " + name;
    }
}

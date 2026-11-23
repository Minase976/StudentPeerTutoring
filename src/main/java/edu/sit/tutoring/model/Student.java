package edu.sit.tutoring.model;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import edu.sit.tutoring.model.enums.UserRole;

/**
 * A student account.
 *
 * <p>Students carry two subject sets because the matching rule needs both sides: what
 * they can <em>teach</em> (FR-06) and what they need <em>help</em> with (FR-07). Another
 * student's "can teach" list is compared with this student's "needs help" list to rank
 * study partners.
 *
 * <p>Subjects are stored as subject codes, not {@code Subject} objects: the code is the
 * primary key in {@code subjects.csv}, and the administrator may rename a subject without
 * rewriting every user row.
 */
public final class Student extends User {

    private final String program;
    private final int yearOfStudy;

    /** LinkedHashSet keeps insertion order so the CSV stays readable and diffs stay small. */
    private final Set<String> teachSubjects = new LinkedHashSet<>();
    private final Set<String> learnSubjects = new LinkedHashSet<>();

    public Student(String id,
                   String fullName,
                   String username,
                   String email,
                   String passwordSalt,
                   String passwordHash,
                   boolean active,
                   LocalDate createdAt,
                   String program,
                   int yearOfStudy,
                   Collection<String> teachSubjects,
                   Collection<String> learnSubjects) {
        super(id, fullName, username, email, passwordSalt, passwordHash,
                UserRole.STUDENT, active, createdAt);
        this.program = ModelChecks.requireText(program, "program");
        this.yearOfStudy = ModelChecks.requirePositive(yearOfStudy, "yearOfStudy");
        addAll(this.teachSubjects, teachSubjects, "teachSubjects");
        addAll(this.learnSubjects, learnSubjects, "learnSubjects");
    }

    @Override
    public String roleLabel() {
        return "Student";
    }

    public String getProgram() {
        return program;
    }

    public int getYearOfStudy() {
        return yearOfStudy;
    }

    /** Read-only view: callers change the set through {@link #addTeachSubject(String)}. */
    public Set<String> getTeachSubjects() {
        return Collections.unmodifiableSet(teachSubjects);
    }

    public Set<String> getLearnSubjects() {
        return Collections.unmodifiableSet(learnSubjects);
    }

    public void addTeachSubject(String subjectCode) {
        teachSubjects.add(ModelChecks.requireText(subjectCode, "subjectCode"));
    }

    public void removeTeachSubject(String subjectCode) {
        teachSubjects.remove(subjectCode);
    }

    public void addLearnSubject(String subjectCode) {
        learnSubjects.add(ModelChecks.requireText(subjectCode, "subjectCode"));
    }

    public void removeLearnSubject(String subjectCode) {
        learnSubjects.remove(subjectCode);
    }

    /**
     * Copies a loaded collection of codes into the internal set.
     *
     * <p>Null is accepted as "no subjects yet" because a newly registered student has an
     * empty list, and the CSV loader will pass null for an empty column.
     */
    private static void addAll(Set<String> target, Collection<String> source, String field) {
        if (source == null) {
            return;
        }
        for (String code : source) {
            target.add(ModelChecks.requireText(code, field + " entry"));
        }
    }
}

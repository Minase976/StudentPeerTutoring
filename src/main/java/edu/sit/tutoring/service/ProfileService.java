package edu.sit.tutoring.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.model.PeerMentor;
import edu.sit.tutoring.model.Student;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.util.InputValidator;

/**
 * What a person may change about themselves (FR-05–FR-08).
 *
 * <p>Two rules shape this class. First, identity is not editable: a profile can change a
 * name and an email address, and nothing else — no username, no role, no registration date —
 * because the rest of the store joins on those. Second, a subject is only accepted when it
 * is in the catalogue ({@link #listSubjects()}), so a mentor cannot invent {@code CS999} and
 * leave the matching rules looking for a subject nobody can find. The catalogue itself is
 * administered on Day 9.
 *
 * <p>Every change is saved through {@link DataManager} before the method returns, so the
 * screen never shows a value that only exists in memory.
 */
public final class ProfileService {

    private final DataManager manager;

    public ProfileService() {
        this(DataManager.getInstance());
    }

    public ProfileService(DataManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    /**
     * The stored instance of an account, by id.
     *
     * <p>A screen may hold a {@link User} from an earlier screen; going back to the store is
     * what makes an edit apply to the row that will be written, not to a copy that a later
     * save would overwrite.
     *
     * @throws IllegalStateException when the account is no longer in the store
     */
    public User getProfile(User user) {
        Objects.requireNonNull(user, "user");
        for (User stored : manager.getData().getUsers()) {
            if (stored.getId().equals(user.getId())) {
                return stored;
            }
        }
        throw new IllegalStateException("That account is no longer in the store.");
    }

    /**
     * Saves the two fields a person owns.
     *
     * @throws IllegalArgumentException if the name is blank or the email is not an address
     */
    public void updateContact(User user, String fullName, String email) {
        String name = InputValidator.requireText(fullName, InputValidator.NAME_REQUIRED);
        String address = InputValidator.requireEmail(email);

        getProfile(user).updateContact(name, address);
        manager.saveUsers();
    }

    /** The catalogue a subject picker is filled from, sorted so the list reads the same twice. */
    public List<Subject> listSubjects() {
        List<Subject> catalogue = new ArrayList<>(manager.getData().getSubjects());
        for (int i = 0; i < catalogue.size() - 1; i++) {
            int first = i;
            for (int j = i + 1; j < catalogue.size(); j++) {
                if (catalogue.get(j).getCode().compareTo(catalogue.get(first).getCode()) < 0) {
                    first = j;
                }
            }
            if (first != i) {
                Subject held = catalogue.get(i);
                catalogue.set(i, catalogue.get(first));
                catalogue.set(first, held);
            }
        }
        return List.copyOf(catalogue);
    }

    // ------------------------------------------------------------------ students (FR-06, FR-07)

    public void addTeachSubject(Student student, String subjectCode) {
        Objects.requireNonNull(student, "student");
        String code = requireCatalogued(subjectCode);
        if (student.getTeachSubjects().contains(code)) {
            throw new IllegalArgumentException("You already listed " + code + " as a subject you teach.");
        }
        student.addTeachSubject(code);
        manager.saveUsers();
    }

    public void removeTeachSubject(Student student, String subjectCode) {
        Objects.requireNonNull(student, "student");
        String code = requireOwned(student.getTeachSubjects(), subjectCode, "teach");
        student.removeTeachSubject(code);
        manager.saveUsers();
    }

    public void addLearnSubject(Student student, String subjectCode) {
        Objects.requireNonNull(student, "student");
        String code = requireCatalogued(subjectCode);
        if (student.getLearnSubjects().contains(code)) {
            throw new IllegalArgumentException("You already asked for help with " + code + ".");
        }
        student.addLearnSubject(code);
        manager.saveUsers();
    }

    public void removeLearnSubject(Student student, String subjectCode) {
        Objects.requireNonNull(student, "student");
        String code = requireOwned(student.getLearnSubjects(), subjectCode, "learn");
        student.removeLearnSubject(code);
        manager.saveUsers();
    }

    // ------------------------------------------------------------------ mentors (FR-08)

    public void addMentorSubject(PeerMentor mentor, String subjectCode) {
        Objects.requireNonNull(mentor, "mentor");
        String code = requireCatalogued(subjectCode);
        if (mentor.getMentorSubjects().contains(code)) {
            throw new IllegalArgumentException("You already mentor " + code + ".");
        }
        mentor.addMentorSubject(code);
        manager.saveUsers();
    }

    public void removeMentorSubject(PeerMentor mentor, String subjectCode) {
        Objects.requireNonNull(mentor, "mentor");
        String code = requireOwned(mentor.getMentorSubjects(), subjectCode, "mentor");
        mentor.removeMentorSubject(code);
        manager.saveUsers();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Returns the catalogue's spelling of a code.
     *
     * <p>The comparison ignores case so "cs102" is accepted, but the value stored is always
     * the catalogue's {@code CS102}: two spellings of one subject would split every later
     * search on it.
     */
    private String requireCatalogued(String subjectCode) {
        String requested = InputValidator.requireText(subjectCode, "Choose a subject first.");
        for (Subject subject : manager.getData().getSubjects()) {
            if (subject.getCode().equalsIgnoreCase(requested)) {
                return subject.getCode();
            }
        }
        throw new IllegalArgumentException(
                "That subject is not in the catalogue yet. Ask an administrator to add it.");
    }

    private static String requireOwned(Iterable<String> owned, String subjectCode, String list) {
        String requested = InputValidator.requireText(subjectCode, "Choose a subject first.");
        for (String code : owned) {
            if (code.equalsIgnoreCase(requested)) {
                return code;
            }
        }
        throw new IllegalArgumentException(
                "That subject is not in your " + list + " list any more.");
    }
}

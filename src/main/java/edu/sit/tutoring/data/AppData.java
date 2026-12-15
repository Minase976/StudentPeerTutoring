package edu.sit.tutoring.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.TutoringRequest;
import edu.sit.tutoring.model.User;

/**
 * Everything the application holds in memory: the five entity lists, the username index
 * and the id counters.
 *
 * <p>It is a plain holder on purpose. Services read and write these collections, and only
 * {@code DataManager} turns them into CSV rows — so this class imports no I/O, no JavaFX
 * and no model behaviour beyond the types themselves. When a load test wants a populated
 * store it builds an {@code AppData} and fills it; no file is involved.
 *
 * <p>The getters return read-only views. {@link #addUser(User)} is the only way a user
 * enters the list, because the username index must never be able to disagree with it.
 */
public final class AppData {

    private final List<User> users = new ArrayList<>();
    private final List<Subject> subjects = new ArrayList<>();
    private final List<StudySpace> spaces = new ArrayList<>();
    private final List<TutoringRequest> requests = new ArrayList<>();
    private final List<Reservation> reservations = new ArrayList<>();

    /** Usernames are matched case-insensitively, so the key is lower-cased. */
    private final Map<String, User> usersByUsername = new HashMap<>();

    /**
     * Highest number issued per id prefix. Not a seventh file: {@code DataManager} reads the
     * ids back from the CSV on load and calls {@link #observeId(String, int)} for each, so
     * numbering continues where the file stopped instead of colliding with an existing row.
     */
    private final Map<String, Integer> counters = new HashMap<>();

    public List<User> getUsers() {
        return Collections.unmodifiableList(users);
    }

    public List<Subject> getSubjects() {
        return Collections.unmodifiableList(subjects);
    }

    public List<StudySpace> getSpaces() {
        return Collections.unmodifiableList(spaces);
    }

    public List<TutoringRequest> getRequests() {
        return Collections.unmodifiableList(requests);
    }

    public List<Reservation> getReservations() {
        return Collections.unmodifiableList(reservations);
    }

    /** Registers a user in the list and in the index in one step. */
    public void addUser(User user) {
        User stored = Objects.requireNonNull(user, "user");
        users.add(stored);
        usersByUsername.put(normalise(stored.getUsername()), stored);
    }

    /** Removes the user from both the list and the index. Returns false if absent. */
    public boolean removeUser(User user) {
        if (!users.remove(user)) {
            return false;
        }
        usersByUsername.remove(normalise(user.getUsername()));
        return true;
    }

    /** @return the account with this username, or {@code null} when nobody has it */
    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        return usersByUsername.get(normalise(username));
    }

    /**
     * Empties the store so a reload starts from what is on disk. The counters go too, since
     * they are derived from the data: clearing them and re-observing the loaded ids is what
     * keeps a second {@code loadAll()} from doubling every list.
     */
    public void clear() {
        users.clear();
        subjects.clear();
        spaces.clear();
        requests.clear();
        reservations.clear();
        usersByUsername.clear();
        counters.clear();
    }

    public void addSubject(Subject subject) {
        subjects.add(Objects.requireNonNull(subject, "subject"));
    }

    /**
     * Swaps one catalogue row for another, in place.
     *
     * <p>Subjects are immutable, so a rename is a replacement rather than a setter; keeping
     * the position means the list a screen is showing does not reorder under the user.
     */
    public void replaceSubject(Subject existing, Subject replacement) {
        int index = subjects.indexOf(existing);
        if (index < 0) {
            throw new IllegalArgumentException("That subject is no longer in the catalogue.");
        }
        subjects.set(index, Objects.requireNonNull(replacement, "replacement"));
    }

    public void addSpace(StudySpace space) {
        spaces.add(Objects.requireNonNull(space, "space"));
    }

    /**
     * Removes a space from the store. The caller is responsible for checking that nothing
     * still refers to it — that rule needs the reservations, which live beside this list and
     * not inside it.
     */
    public boolean removeSpace(StudySpace space) {
        return spaces.remove(space);
    }

    public void addRequest(TutoringRequest request) {
        requests.add(Objects.requireNonNull(request, "request"));
    }

    public void addReservation(Reservation reservation) {
        reservations.add(Objects.requireNonNull(reservation, "reservation"));
    }

    /**
     * Rebuilds the index from the list. Needed after a load, and after anything that edits
     * a username — two lookups for one user would be a data bug that is hard to see.
     */
    public void rebuildUsernameIndex() {
        usersByUsername.clear();
        for (User user : users) {
            usersByUsername.put(normalise(user.getUsername()), user);
        }
    }

    /**
     * Issues the next id for a prefix, e.g. {@code nextId("SL")} → {@code SL-0001}.
     * Numbers are padded so that a text sort and a numeric sort agree in the CSV.
     *
     * <p>{@code SP-001} is three digits (blueprint 4.3) while every other prefix uses four,
     * so the width is per prefix rather than one global format.
     */
    public String nextId(String prefix) {
        String key = requirePrefix(prefix);
        int next = currentCount(key) + 1;
        counters.put(key, next);
        if ("SP".equals(key)) {
            return String.format("%s-%03d", key, next);
        }
        return String.format("%s-%04d", key, next);
    }

    /** Records a counter observed in a loaded file, so new ids cannot collide with it. */
    public void observeId(String prefix, int usedNumber) {
        String key = requirePrefix(prefix);
        if (usedNumber > currentCount(key)) {
            counters.put(key, usedNumber);
        }
    }

    private int currentCount(String key) {
        Integer current = counters.get(key);
        return current == null ? 0 : current;
    }

    private static String requirePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("prefix must not be blank");
        }
        return prefix.trim().toUpperCase();
    }

    private static String normalise(String username) {
        return username.trim().toLowerCase();
    }
}

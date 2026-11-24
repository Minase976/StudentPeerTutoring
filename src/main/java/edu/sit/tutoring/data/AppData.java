package edu.sit.tutoring.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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

    /** Highest number issued per id prefix; persisted on Day 5 so ids survive a restart. */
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

    public Optional<User> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(usersByUsername.get(normalise(username)));
    }

    public void addSubject(Subject subject) {
        subjects.add(Objects.requireNonNull(subject, "subject"));
    }

    public void addSpace(StudySpace space) {
        spaces.add(Objects.requireNonNull(space, "space"));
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
     * Issues the next id for a prefix, e.g. {@code nextId("SLT")} → {@code SLT-0001}.
     * Numbers are padded so that a text sort and a numeric sort agree in the CSV.
     */
    public String nextId(String prefix) {
        String key = requirePrefix(prefix);
        int next = counters.merge(key, 1, Integer::sum);
        return String.format("%s-%04d", key, next);
    }

    /** Records a counter observed in a loaded file, so new ids cannot collide with it. */
    public void observeId(String prefix, int usedNumber) {
        String key = requirePrefix(prefix);
        counters.merge(key, usedNumber, Math::max);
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

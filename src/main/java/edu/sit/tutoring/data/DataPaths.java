package edu.sit.tutoring.data;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Answers <em>where</em> the store lives, and nothing about <em>what</em> is in it.
 *
 * <p>Every CSV name is written here once. The alternative — each save method joining
 * {@code "data/" + "users.csv"} itself — means a typo or a moved folder has to be hunted
 * through the whole data layer, and a test cannot point the store at a scratch folder.
 * That is why this class is an instance with a root path instead of a bag of statics:
 * {@code new DataPaths(Path.of("target/test-data/x"))} is how the D5 round-trip tests
 * avoid touching the real {@code data/} folder.
 *
 * <p>Nothing here opens a file; creating the folder is the only side effect, and it is
 * explicit in {@link #ensureDataDir()}.
 */
public final class DataPaths {

    /** The one runtime folder, relative to the working directory the app is started in. */
    public static final Path DEFAULT_ROOT = Path.of("data");

    private final Path root;

    public DataPaths() {
        this(DEFAULT_ROOT);
    }

    public DataPaths(Path root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    public Path dataDir() {
        return root;
    }

    public Path usersFile() {
        return root.resolve("users.csv");
    }

    public Path subjectsFile() {
        return root.resolve("subjects.csv");
    }

    public Path spacesFile() {
        return root.resolve("spaces.csv");
    }

    public Path availabilityFile() {
        return root.resolve("availability.csv");
    }

    public Path requestsFile() {
        return root.resolve("requests.csv");
    }

    public Path reservationsFile() {
        return root.resolve("reservations.csv");
    }

    /** Every file the store owns, in load order. Handy for "delete the data and run". */
    public List<Path> allFiles() {
        List<Path> files = new ArrayList<>();
        files.add(usersFile());
        files.add(subjectsFile());
        files.add(spacesFile());
        files.add(availabilityFile());
        files.add(requestsFile());
        files.add(reservationsFile());
        return files;
    }

    /**
     * Creates {@code data/} if it does not exist yet, so the first run on a clean machine
     * leaves a visible folder rather than an empty window and a question.
     *
     * <p>Wrapped as {@link UncheckedIOException} because the callers are startup code and
     * the data layer's own {@code DataAccessException} arrives on Day 5; until then an
     * unreadable folder is a build/startup problem, not a business rule.
     */
    public void ensureDataDir() {
        try {
            Files.createDirectories(root);
        } catch (IOException cause) {
            throw new UncheckedIOException("Cannot create data folder " + root, cause);
        }
    }
}

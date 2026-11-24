package edu.sit.tutoring.data;

import java.util.Objects;

/**
 * The single owner of the store (NFR-01). Today it is a skeleton: it knows the paths,
 * holds the one {@link AppData} instance and hands out ids. The CSV read/write bodies
 * arrive on Day 5.
 *
 * <p>It is a singleton because the whole application must read and write the same
 * collections; a second {@code DataManager} would be a second, silently diverging copy of
 * every list. Tests that need isolation construct {@link AppData} and {@link DataPaths}
 * directly instead of the singleton.
 *
 * <p>{@link #loadAll()} deliberately does two things only: make sure {@code data/} exists
 * and leave the lists empty. An empty list is the correct answer for a first run, and it
 * keeps Day 4's outcome — "the folder is created on a machine that never had it" —
 * checkable before any file format is fixed.
 */
public final class DataManager {

    private static final DataManager INSTANCE = new DataManager(new DataPaths());

    private final DataPaths paths;
    private final AppData data = new AppData();

    /** Package-private on purpose: only the singleton exists in the application. */
    DataManager(DataPaths paths) {
        this.paths = Objects.requireNonNull(paths, "paths");
    }

    public static DataManager getInstance() {
        return INSTANCE;
    }

    public AppData getData() {
        return data;
    }

    public DataPaths getPaths() {
        return paths;
    }

    /** Prepares the store for use. Called once at startup, before the first screen. */
    public void loadAll() {
        paths.ensureDataDir();
        data.rebuildUsernameIndex();
    }

    /** The id source for every entity the user creates from now on. */
    public String nextId(String prefix) {
        return data.nextId(prefix);
    }
}

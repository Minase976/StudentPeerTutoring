package edu.sit.tutoring.data;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import edu.sit.tutoring.model.Administrator;
import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.PeerMentor;
import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.Student;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.TutoringRequest;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.RequestStatus;
import edu.sit.tutoring.model.enums.ReservationStatus;
import edu.sit.tutoring.model.enums.SpaceType;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.util.CsvUtil;
import edu.sit.tutoring.util.DataAccessException;

/**
 * The single owner of the store (NFR-01): it turns {@link AppData} into the six CSV files
 * and back, and hands out ids.
 *
 * <p>It is a singleton because the whole application must read and write the same
 * collections; a second {@code DataManager} would be a second, silently diverging copy of
 * every list. Tests that need isolation construct their own instance with a scratch
 * {@link DataPaths} — the constructor is package-private for exactly that.
 *
 * <p><b>Writing.</b> Every save goes temp file → backup → atomic rename: the complete new
 * text is written to {@code <name>.csv.tmp}, the current file is copied to
 * {@code <name>.csv.bak}, and only then is the temp file moved into place. Two things can
 * go wrong at any moment — the power, or the user closing the laptop mid-write — and both
 * leave the old file intact plus a {@code .bak} and a {@code .tmp} to explain what
 * happened. Writing straight over {@code users.csv} would leave a half file that parses
 * into silently missing users.
 *
 * <p><b>Reading.</b> Missing file → empty list, which is the right answer on a first run.
 * A row with the wrong number of columns, an unparsable date, an unknown role or a
 * duplicate username is skipped and counted, never thrown (R4: a hand-edited file must not
 * stop the app from starting). The count is returned by {@link #loadAll()} so the UI can
 * say once, in the banner, that something was ignored.
 *
 * <p>The methods are not synchronised: the application is single-threaded (a JavaFX
 * application thread plus the UI), and a lock here would only hide a call from the wrong
 * thread instead of surfacing it.
 */
public final class DataManager {

    /** Id prefixes (blueprint 4.3). Subjects have no generated id: their code is the key. */
    public static final String ID_USER = "U";
    public static final String ID_SPACE = "SP";
    public static final String ID_SLOT = "SL";
    public static final String ID_REQUEST = "RQ";
    public static final String ID_RESERVATION = "RS";

    /*
     * Column order is the file format, so it lives in one list per file and both the writer
     * and the header check read from it. A loader that indexes cells by number would need
     * the same list twice and could drift from it silently.
     *
     * users.csv differs from blueprint 4.1 in one place: createdAt is appended as a fifteenth
     * column. The model needs a registration date (User.createdAt), and inventing "today"
     * on every load would silently rewrite history.
     */
    private static final List<String> USER_COLUMNS = Arrays.asList(
            "id", "role", "fullName", "username", "email", "salt", "hash", "active",
            "program", "yearOfStudy", "staffTitle", "teachSubjects", "learnSubjects",
            "mentorSubjects", "createdAt");
    private static final List<String> SUBJECT_COLUMNS = Arrays.asList("code", "name");
    private static final List<String> SPACE_COLUMNS = Arrays.asList(
            "id", "name", "location", "capacity", "type", "active");
    private static final List<String> SLOT_COLUMNS = Arrays.asList(
            "slotId", "ownerType", "ownerId", "dayOfWeek", "startTime", "endTime");
    private static final List<String> REQUEST_COLUMNS = Arrays.asList(
            "id", "studentId", "targetId", "subjectCode", "message", "status",
            "createdAt", "respondedAt");
    private static final List<String> RESERVATION_COLUMNS = Arrays.asList(
            "id", "requestId", "spaceId", "reservedById", "date", "startTime", "endTime",
            "status", "createdAt");

    /** Times are stored to the minute; a LocalTime's own toString would add seconds. */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private static final char SET_SEPARATOR = '|';

    private static final DataManager INSTANCE = new DataManager(new DataPaths());

    private final DataPaths paths;
    private final AppData data = new AppData();

    /**
     * The application uses the singleton, but a test or a service test needs its own store
     * over a scratch folder in {@code target/test-data/} (AGENTS.md). Keeping the store
     * injectable is what makes "register writes a CSV row" testable without touching the
     * real {@code data/} folder.
     */
    public DataManager(DataPaths paths) {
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

    /**
     * Reads every file into the store. Called once at startup, before the first screen.
     *
     * <p>Order matters for availability only: a slot has an owner, so users and spaces have
     * to be in memory before their slots can be attached. The other files are independent.
     *
     * @return how many rows were skipped as unreadable; 0 on a clean store
     * @throws DataAccessException if a file exists but cannot be opened
     */
    public int loadAll() {
        paths.ensureDataDir();
        data.clear();

        int skipped = 0;
        skipped += loadSubjects();
        skipped += loadUsers();
        skipped += loadSpaces();
        skipped += loadAvailability();
        skipped += loadRequests();
        skipped += loadReservations();

        data.rebuildUsernameIndex();
        observeIds();
        return skipped;
    }

    /**
     * Fills an empty store with the demo dataset (FR-30).
     *
     * <p>"Empty" means every list is empty, not just one: a store with a single user in it
     * is the person's data, and adding our example accounts to it would be worse than
     * starting with nothing.
     *
     * @return true when the seed was written, false when the existing data was left alone
     */
    public boolean seedIfEmpty() {
        boolean empty = data.getUsers().isEmpty()
                && data.getSubjects().isEmpty()
                && data.getSpaces().isEmpty()
                && data.getRequests().isEmpty()
                && data.getReservations().isEmpty();
        if (!empty) {
            return false;
        }
        SeedData.populate(data);
        saveAll();
        return true;
    }

    /** Writes all six files. Used by the D5 round-trip test and after a bulk change. */
    public void saveAll() {
        saveUsers();
        saveSubjects();
        saveSpaces();
        saveAvailability();
        saveRequests();
        saveReservations();
    }

    /** The id source for every entity the user creates from now on. */
    public String nextId(String prefix) {
        return data.nextId(prefix);
    }

    // ------------------------------------------------------------------ saving

    public void saveUsers() {
        List<String> rows = new ArrayList<>(data.getUsers().size());
        for (User user : data.getUsers()) {
            rows.add(CsvUtil.formatLine(userRow(user)));
        }
        write(paths.usersFile(), USER_COLUMNS, rows);
    }

    public void saveSubjects() {
        List<String> rows = new ArrayList<>(data.getSubjects().size());
        for (Subject subject : data.getSubjects()) {
            rows.add(CsvUtil.formatLine(Arrays.asList(subject.getCode(), subject.getName())));
        }
        write(paths.subjectsFile(), SUBJECT_COLUMNS, rows);
    }

    public void saveSpaces() {
        List<String> rows = new ArrayList<>(data.getSpaces().size());
        for (StudySpace space : data.getSpaces()) {
            rows.add(CsvUtil.formatLine(Arrays.asList(
                    space.getId(),
                    space.getName(),
                    space.getLocation(),
                    Integer.toString(space.getCapacity()),
                    space.getType().name(),
                    Boolean.toString(space.isActive()))));
        }
        write(paths.spacesFile(), SPACE_COLUMNS, rows);
    }

    /**
     * Both kinds of slot live in one file, because their columns are identical and the
     * {@code ownerType} column already says which is which. Splitting them into two files
     * would mean two copies of the same read/write code for no gain.
     */
    public void saveAvailability() {
        List<String> rows = new ArrayList<>();
        for (User user : data.getUsers()) {
            if (user instanceof PeerMentor) {
                PeerMentor mentor = (PeerMentor) user;
                for (AvailabilitySlot slot : mentor.getAvailability()) {
                    rows.add(CsvUtil.formatLine(slotRow(slot)));
                }
            }
        }
        for (StudySpace space : data.getSpaces()) {
            for (AvailabilitySlot slot : space.getSlots()) {
                rows.add(CsvUtil.formatLine(slotRow(slot)));
            }
        }
        write(paths.availabilityFile(), SLOT_COLUMNS, rows);
    }

    public void saveRequests() {
        List<String> rows = new ArrayList<>(data.getRequests().size());
        for (TutoringRequest request : data.getRequests()) {
            rows.add(CsvUtil.formatLine(Arrays.asList(
                    request.getId(),
                    request.getStudentId(),
                    request.getTargetId(),
                    request.getSubjectCode(),
                    request.getMessage(),
                    request.getStatus().name(),
                    request.getCreatedAt().toString(),
                    request.getRespondedAt() == null ? "" : request.getRespondedAt().toString())));
        }
        write(paths.requestsFile(), REQUEST_COLUMNS, rows);
    }

    public void saveReservations() {
        List<String> rows = new ArrayList<>(data.getReservations().size());
        for (Reservation reservation : data.getReservations()) {
            rows.add(CsvUtil.formatLine(Arrays.asList(
                    reservation.getId(),
                    reservation.getRequestId(),
                    reservation.getSpaceId(),
                    reservation.getReservedById(),
                    reservation.getDate().toString(),
                    reservation.getStart().format(TIME),
                    reservation.getEnd().format(TIME),
                    reservation.getStatus().name(),
                    reservation.getCreatedAt().toString())));
        }
        write(paths.reservationsFile(), RESERVATION_COLUMNS, rows);
    }

    private List<String> userRow(User user) {
        // Columns that do not apply to this role stay empty (blueprint 4.1): a CSV where
        // every row has every column is easier to eyeball than one that changes width.
        String program = "";
        String yearOfStudy = "";
        String staffTitle = "";
        String teachSubjects = "";
        String learnSubjects = "";
        String mentorSubjects = "";

        if (user instanceof Student) {
            Student student = (Student) user;
            program = student.getProgram();
            yearOfStudy = Integer.toString(student.getYearOfStudy());
            teachSubjects = join(student.getTeachSubjects());
            learnSubjects = join(student.getLearnSubjects());
        } else if (user instanceof PeerMentor) {
            PeerMentor mentor = (PeerMentor) user;
            mentorSubjects = join(mentor.getMentorSubjects());
        } else if (user instanceof Administrator) {
            Administrator administrator = (Administrator) user;
            staffTitle = administrator.getStaffTitle();
        }

        return Arrays.asList(user.getId(), user.getRole().name(), user.getFullName(),
                user.getUsername(), user.getEmail(), user.getPasswordSalt(),
                user.getPasswordHash(), Boolean.toString(user.isActive()),
                program, yearOfStudy, staffTitle, teachSubjects, learnSubjects,
                mentorSubjects, user.getCreatedAt().toString());
    }

    private static List<String> slotRow(AvailabilitySlot slot) {
        return Arrays.asList(slot.getId(), slot.getOwnerType(), slot.getOwnerId(),
                slot.getDay().name(), slot.getStart().format(TIME), slot.getEnd().format(TIME));
    }

    /**
     * The whole write strategy in one place (blueprint 4, NFR-05).
     *
     * <p>The backup is taken <em>after</em> the new text is completely on disk and
     * <em>before</em> the rename: if the write itself fails, the previous file has not been
     * touched at all, so there is nothing to recover from and the {@code .bak} would only
     * be a copy of the good file. This order gives one useful backup instead of two
     * half-truths.
     */
    private void write(Path target, List<String> columns, List<String> rows) {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Path backup = target.resolveSibling(target.getFileName() + ".bak");

        try {
            Files.createDirectories(target.getParent());

            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(CsvUtil.formatLine(columns));
                writer.newLine();
                for (String row : rows) {
                    writer.write(row);
                    writer.newLine();
                }
            }

            if (Files.exists(target)) {
                Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            moveIntoPlace(temp, target);
        } catch (IOException cause) {
            deleteQuietly(temp);
            throw DataAccessException.saveFailed(target, cause);
        }
    }

    /**
     * Renames the finished temp file over the real one.
     *
     * <p>{@code ATOMIC_MOVE} promises the target is never observed half-written. On a
     * network share or a FAT stick the filesystem cannot promise that, and Java says so with
     * {@link AtomicMoveNotSupportedException}; falling back to a plain replace is better
     * than refusing to save, because the {@code .bak} written a moment earlier still holds
     * the previous version.
     */
    private static void moveIntoPlace(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException notAtomic) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // Nothing useful to do: the save has already failed and the temp file is named
            // so that a human can delete it.
        }
    }

    // ------------------------------------------------------------------ loading

    private int loadSubjects() {
        CsvFile file = read(paths.subjectsFile(), SUBJECT_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                data.addSubject(new Subject(text(row, "code"), text(row, "name")));
            } catch (RuntimeException broken) {
                // Blank code or blank name: one bad row must not stop the catalogue loading.
                skipped++;
            }
        }
        return skipped;
    }

    private int loadUsers() {
        CsvFile file = read(paths.usersFile(), USER_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                User user = toUser(row);
                // Rule 4.4.1: one username, case-insensitively. The index already answers
                // that question, so a duplicate row is skipped rather than overwriting.
                if (data.findByUsername(user.getUsername()) != null) {
                    skipped++;
                    continue;
                }
                data.addUser(user);
            } catch (RuntimeException broken) {
                skipped++;
            }
        }
        return skipped;
    }

    private static User toUser(Map<String, String> row) {
        UserRole role = UserRole.valueOf(text(row, "role").trim().toUpperCase());
        String id = text(row, "id");
        String fullName = text(row, "fullName");
        String username = text(row, "username");
        String email = text(row, "email");
        String salt = text(row, "salt");
        String hash = text(row, "hash");
        boolean active = parseActive(text(row, "active"));
        LocalDate createdAt = LocalDate.parse(text(row, "createdAt"));

        User user;
        switch (role) {
            case STUDENT:
                user = new Student(id, fullName, username, email, salt, hash, active,
                        createdAt, text(row, "program"),
                        Integer.parseInt(text(row, "yearOfStudy")),
                        splitSet(text(row, "teachSubjects")),
                        splitSet(text(row, "learnSubjects")));
                break;
            // Availability is attached later, from availability.csv, because the slots are
            // not in this row.
            case PEER_MENTOR:
                user = new PeerMentor(id, fullName, username, email, salt, hash,
                        active, createdAt, splitSet(text(row, "mentorSubjects")), null);
                break;
            case ADMINISTRATOR:
                user = new Administrator(id, fullName, username, email, salt, hash,
                        active, createdAt, text(row, "staffTitle"));
                break;
            default:
                throw new IllegalArgumentException("Unknown role " + role);
        }
        return user;
    }

    private int loadSpaces() {
        CsvFile file = read(paths.spacesFile(), SPACE_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                data.addSpace(new StudySpace(
                        text(row, "id"),
                        text(row, "name"),
                        text(row, "location"),
                        Integer.parseInt(text(row, "capacity")),
                        SpaceType.valueOf(text(row, "type").trim().toUpperCase()),
                        parseActive(text(row, "active")),
                        null));
            } catch (RuntimeException broken) {
                skipped++;
            }
        }
        return skipped;
    }

    private int loadAvailability() {
        CsvFile file = read(paths.availabilityFile(), SLOT_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                AvailabilitySlot slot = new AvailabilitySlot(
                        text(row, "slotId"),
                        text(row, "ownerType").trim().toUpperCase(),
                        text(row, "ownerId"),
                        DayOfWeek.valueOf(text(row, "dayOfWeek").trim().toUpperCase()),
                        LocalTime.parse(text(row, "startTime"), TIME),
                        LocalTime.parse(text(row, "endTime"), TIME));
                if (!attach(slot)) {
                    skipped++;
                }
            } catch (RuntimeException broken) {
                skipped++;
            }
        }
        return skipped;
    }

    /**
     * Puts a slot on the mentor or space it belongs to.
     *
     * @return false when the owner is missing or the slot is already there, both of which
     *         are file errors the banner should mention rather than silently accept
     */
    private boolean attach(AvailabilitySlot slot) {
        if (AvailabilitySlot.OWNER_USER.equals(slot.getOwnerType())) {
            for (User user : data.getUsers()) {
                if (user.getId().equals(slot.getOwnerId()) && user instanceof PeerMentor) {
                    PeerMentor mentor = (PeerMentor) user;
                    if (mentor.getAvailability().contains(slot)) {
                        return false;
                    }
                    mentor.addAvailability(slot);
                    return true;
                }
            }
            return false;
        }

        for (StudySpace space : data.getSpaces()) {
            if (space.getId().equals(slot.getOwnerId())) {
                if (space.getSlots().contains(slot)) {
                    return false;
                }
                space.addSlot(slot);
                return true;
            }
        }
        return false;
    }

    private int loadRequests() {
        CsvFile file = read(paths.requestsFile(), REQUEST_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                String respondedAt = text(row, "respondedAt");
                data.addRequest(new TutoringRequest(
                        text(row, "id"),
                        text(row, "studentId"),
                        text(row, "targetId"),
                        text(row, "subjectCode"),
                        text(row, "message"),
                        RequestStatus.valueOf(text(row, "status").trim().toUpperCase()),
                        LocalDate.parse(text(row, "createdAt")),
                        respondedAt.isBlank() ? null : LocalDate.parse(respondedAt)));
            } catch (RuntimeException broken) {
                skipped++;
            }
        }
        return skipped;
    }

    private int loadReservations() {
        CsvFile file = read(paths.reservationsFile(), RESERVATION_COLUMNS);
        int skipped = file.skipped();
        for (Map<String, String> row : file.rows()) {
            try {
                data.addReservation(new Reservation(
                        text(row, "id"),
                        text(row, "requestId"),
                        text(row, "spaceId"),
                        text(row, "reservedById"),
                        LocalDate.parse(text(row, "date")),
                        LocalTime.parse(text(row, "startTime"), TIME),
                        LocalTime.parse(text(row, "endTime"), TIME),
                        ReservationStatus.valueOf(text(row, "status").trim().toUpperCase()),
                        LocalDate.parse(text(row, "createdAt"))));
            } catch (RuntimeException broken) {
                skipped++;
            }
        }
        return skipped;
    }

    /**
     * Reads one file into rows keyed by column name.
     *
     * <p>Working by name instead of by index is what lets {@link #toUser} say
     * {@code text(row, "email")}: an inserted column cannot shift every field by one, and a
     * missing column reads as empty, which the model then rejects as a broken row.
     *
     * <p>The first line is treated as a header only when its first cell is the expected
     * column name. A file written by hand without a header therefore still loads, which is
     * the difference between a forgiving loader and one that silently discards everything.
     */
    private CsvFile read(Path file, List<String> expectedColumns) {
        if (Files.notExists(file)) {
            return new CsvFile(Arrays.asList(), 0);
        }

        List<Map<String, String>> rows = new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            List<String> names = expectedColumns;

            if (line != null) {
                line = stripByteOrderMark(line);
                if (looksLikeHeader(line, expectedColumns)) {
                    names = CsvUtil.parseLine(line);
                    line = reader.readLine();
                }
            }

            while (line != null) {
                List<String> cells = CsvUtil.parseLine(line);
                boolean blank = cells.size() == 1 && cells.get(0).isBlank();
                // Wrong width and blank lines are the same problem: a row that cannot be
                // trusted. Count it, skip it, keep the rest of the file (R4).
                if (blank || cells.size() != names.size()) {
                    skipped++;
                } else {
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 0; i < names.size(); i++) {
                        row.put(names.get(i), cells.get(i));
                    }
                    rows.add(row);
                }
                line = reader.readLine();
            }
        } catch (IOException cause) {
            throw DataAccessException.loadFailed(file, cause);
        }

        return new CsvFile(rows, skipped);
    }

    /**
     * Rebuilds every id counter from the loaded rows (blueprint 4.3), so the first new
     * student after a restart is not {@code U-0001} again. Anything without a
     * {@code prefix-number} shape (a subject code such as {@code CS102}) is ignored.
     */
    private void observeIds() {
        for (User user : data.getUsers()) {
            observeId(user.getId());
        }
        for (StudySpace space : data.getSpaces()) {
            observeId(space.getId());
            for (AvailabilitySlot slot : space.getSlots()) {
                observeId(slot.getId());
            }
        }
        for (User user : data.getUsers()) {
            if (user instanceof PeerMentor) {
                PeerMentor mentor = (PeerMentor) user;
                for (AvailabilitySlot slot : mentor.getAvailability()) {
                    observeId(slot.getId());
                }
            }
        }
        for (TutoringRequest request : data.getRequests()) {
            observeId(request.getId());
        }
        for (Reservation reservation : data.getReservations()) {
            observeId(reservation.getId());
        }
    }

    private void observeId(String id) {
        int dash = id.lastIndexOf('-');
        if (dash <= 0 || dash == id.length() - 1) {
            return;
        }
        try {
            data.observeId(id.substring(0, dash), Integer.parseInt(id.substring(dash + 1)));
        } catch (NumberFormatException notAnId) {
            // A hand-written or subject-style key: there is no counter to advance.
        }
    }

    private static boolean looksLikeHeader(String line, List<String> expectedColumns) {
        List<String> cells = CsvUtil.parseLine(line);
        return !cells.isEmpty() && cells.get(0).trim().equalsIgnoreCase(expectedColumns.get(0));
    }

    private static String stripByteOrderMark(String line) {
        return line.startsWith("\uFEFF") ? line.substring(1) : line;
    }

    /** Missing column and empty column mean the same thing to the caller. */
    private static String text(Map<String, String> row, String column) {
        String value = row.get(column);
        return value == null ? "" : value;
    }

    private static boolean parseActive(String value) {
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw new IllegalArgumentException("active must be true or false, was " + value);
    }

    private static List<String> splitSet(String field) {
        List<String> values = new ArrayList<>();
        for (String part : field.split("\\|")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                values.add(trimmed);
            }
        }
        return values;
    }

    private static String join(Iterable<String> values) {
        return String.join(String.valueOf(SET_SEPARATOR), values);
    }

    /** One file's rows plus the count of lines that could not be used. */
    private static final class CsvFile {

        private final List<Map<String, String>> rows;
        private final int skipped;

        private CsvFile(List<Map<String, String>> rows, int skipped) {
            this.rows = rows;
            this.skipped = skipped;
        }

        private List<Map<String, String>> rows() {
            return rows;
        }

        private int skipped() {
            return skipped;
        }
    }
}

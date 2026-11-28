package edu.sit.tutoring.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.data.DataPaths;
import edu.sit.tutoring.model.Administrator;
import edu.sit.tutoring.model.PeerMentor;
import edu.sit.tutoring.model.Student;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.util.InvalidLoginException;
import edu.sit.tutoring.util.PasswordUtil;

/**
 * The administrator's two jobs (FR-10, FR-11): the catalogue every picker reads, and the
 * active flag that decides whether an account may sign in at all.
 *
 * <p>The catalogue half is tested through a rename, because a rename is where a code-based
 * catalogue either holds or quietly breaks every profile that references it.
 */
class AdminServiceTest {

    private static final Path ROOT = Path.of("target", "test-data", "AdminServiceTest");
    private static final LocalDate JOINED = LocalDate.of(2026, 11, 30);
    private static final String PASSWORD = "Sit#2026!pass";

    private DataManager manager;
    private AdminService admins;

    @BeforeEach
    void freshStore() throws IOException {
        deleteQuietly(ROOT);
        manager = new DataManager(new DataPaths(ROOT));
        manager.loadAll();
        admins = new AdminService(manager);

        manager.getData().addUser(administrator("U-0100", "chen"));
        manager.saveUsers();
    }

    @AfterEach
    void cleanUp() throws IOException {
        deleteQuietly(ROOT);
    }

    // ------------------------------------------------------------------ catalogue

    @Test
    void anAddedSubjectIsOnDiskAndSurvivesARestart() throws IOException {
        admins.addSubject("cs102", "Databases");

        assertEquals("CS102", admins.listSubjects().get(0).getCode(),
                "a code is stored upper-case so one subject has one spelling");
        assertTrue(Files.readString(new DataPaths(ROOT).subjectsFile()).contains("Databases"));

        assertEquals("Databases", reopenedStore().getData().getSubjects().get(0).getName());
    }

    @Test
    void aDuplicateCodeIsRefusedCaseInsensitively() {
        admins.addSubject("CS102", "Databases");

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                () -> admins.addSubject("cs102", "Databases II"));

        assertTrue(refused.getMessage().contains("already"), refused.getMessage());
        assertEquals(1, admins.listSubjects().size(), "a refusal stores nothing");
    }

    @Test
    void renamingASubjectKeepsItsCodeAndEveryProfileThatNamesIt() {
        admins.addSubject("CS102", "Databases");
        PeerMentor mentor = new PeerMentor("U-0002", "Bilal Khan", "bilal",
                "bilal@student.sit.edu", "salt", "hash", true, JOINED, Set.of("CS102"), List.of());
        manager.getData().addUser(mentor);
        manager.saveUsers();

        admins.renameSubject("cs102", "Database Systems");

        assertEquals("Database Systems", admins.listSubjects().get(0).getName());
        assertEquals("CS102", admins.listSubjects().get(0).getCode());
        assertEquals(Set.of("CS102"), mentor.getMentorSubjects(),
                "a rename changes the label, never the key a profile stores");

        assertEquals("Database Systems",
                reopenedStore().getData().getSubjects().get(0).getName());
    }

    @Test
    void renamingAnUnknownSubjectIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> admins.renameSubject("CS999", "Nothing"));
    }

    // ------------------------------------------------------------------ users

    @Test
    void aDeactivatedAccountCannotSignInUntilItIsReactivated() {
        User chen = manager.getData().findByUsername("chen").orElseThrow();
        // A second administrator, so the last-active rule does not answer the question this
        // test is asking.
        manager.getData().addUser(administrator("U-0101", "mei"));
        manager.saveUsers();
        AuthService auth = new AuthService(manager);

        assertEquals(chen, auth.login("chen", PASSWORD.toCharArray()));

        admins.setActive(chen, false);

        InvalidLoginException refused = assertThrows(InvalidLoginException.class,
                () -> auth.login("chen", PASSWORD.toCharArray()));
        assertTrue(refused.getMessage().contains("deactivated"), refused.getMessage());

        assertThrows(InvalidLoginException.class,
                () -> new AuthService(reopenedStore()).login("chen", PASSWORD.toCharArray()),
                "the flag is on disk, not only in memory");

        admins.setActive(chen, true);
        assertEquals(chen, auth.login("chen", PASSWORD.toCharArray()));
    }

    @Test
    void theLastActiveAdministratorCannotBeDeactivated() {
        User chen = manager.getData().findByUsername("chen").orElseThrow();
        User mei = administrator("U-0101", "mei");
        manager.getData().addUser(mei);
        manager.saveUsers();

        admins.setActive(chen, false);
        assertFalse(chen.isActive());

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                () -> admins.setActive(mei, false));

        assertTrue(refused.getMessage().contains("last active administrator"), refused.getMessage());
        assertTrue(mei.isActive(), "the refusal must leave the account usable");
    }

    @Test
    void anAccountThatIsNotInTheStoreIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> admins.setActive(administrator("U-9999", "ghost"), false));
    }

    @Test
    void theUserListIsGroupedByRoleThenByUsername() {
        manager.getData().addUser(new Student("U-0002", "Zara Idris", "zara",
                "zara@student.sit.edu", "salt", "hash", true, JOINED, "BSc IT", 1,
                List.of(), List.of()));
        manager.getData().addUser(new PeerMentor("U-0003", "Bilal Khan", "bilal",
                "bilal@student.sit.edu", "salt", "hash", true, JOINED, List.of(), List.of()));
        manager.saveUsers();

        List<UserRole> roles = admins.listUsers().stream().map(User::getRole).toList();

        assertEquals(List.of(UserRole.STUDENT, UserRole.PEER_MENTOR, UserRole.ADMINISTRATOR), roles);
        assertEquals("zara", admins.listUsers().get(0).getUsername());
    }

    // ------------------------------------------------------------------ helpers

    private static Administrator administrator(String id, String username) {
        String salt = PasswordUtil.newSaltBase64();
        return new Administrator(id, "Chen Wei", username, username + "@sit.edu.sg",
                salt, PasswordUtil.hash(PASSWORD.toCharArray(), salt), true, JOINED, "Registrar");
    }

    private DataManager reopenedStore() {
        DataManager reopened = new DataManager(new DataPaths(ROOT));
        reopened.loadAll();
        return reopened;
    }

    private static void deleteQuietly(Path folder) throws IOException {
        if (Files.notExists(folder)) {
            return;
        }
        try (var entries = Files.walk(folder)) {
            for (Path entry : entries.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(entry);
            }
        }
    }
}

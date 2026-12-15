package edu.sit.tutoring.ui.controller;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.Reservation;
import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.SpaceType;
import edu.sit.tutoring.service.AdminService;
import edu.sit.tutoring.service.DashboardService;
import edu.sit.tutoring.service.MentorService;
import edu.sit.tutoring.service.ReservationService;
import edu.sit.tutoring.service.StudySpaceService;
import edu.sit.tutoring.service.TutoringRequestService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.ui.component.NotificationComponent;
import edu.sit.tutoring.ui.component.Sidebar;
import edu.sit.tutoring.util.InputValidator;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * The administrator dashboard (FR-10–FR-13): the account list, the subject catalogue and the
 * spaces.
 *
 * <p>Every table is read-only and every change is a button, so there is one path through the
 * services. The controller itself decides nothing: it reads the form, calls
 * {@link AdminService} or {@link StudySpaceService}, and re-reads the store afterwards —
 * which is why a refused change leaves the table exactly as it was.
 */
public final class AdminDashboardController {

    private final SceneNavigator navigator;
    private final AdminService adminService = new AdminService();
    private final StudySpaceService spaceService = new StudySpaceService();
    private final ReservationService reservationService = new ReservationService();
    private final TutoringRequestService requestService = new TutoringRequestService();
    private final DashboardService dashboardService = new DashboardService();

    @FXML private Sidebar sidebar;
    @FXML private NotificationComponent notification;
    @FXML private FlowPane cardsBox;

    @FXML private TableView<StudySpace> spacesTable;
    @FXML private TableColumn<StudySpace, String> spaceNameColumn;
    @FXML private TableColumn<StudySpace, String> spaceLocationColumn;
    @FXML private TableColumn<StudySpace, Number> spaceCapacityColumn;
    @FXML private TableColumn<StudySpace, String> spaceTypeColumn;
    @FXML private TableColumn<StudySpace, String> spaceActiveColumn;

    @FXML private TextField spaceNameField;
    @FXML private TextField spaceLocationField;
    @FXML private TextField spaceCapacityField;
    @FXML private ComboBox<SpaceType> spaceTypeBox;

    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> userUsernameColumn;
    @FXML private TableColumn<User, String> userNameColumn;
    @FXML private TableColumn<User, String> userRoleColumn;
    @FXML private TableColumn<User, String> userEmailColumn;
    @FXML private TableColumn<User, String> userActiveColumn;

    @FXML private TableView<Subject> subjectsTable;
    @FXML private TableColumn<Subject, String> subjectCodeColumn;
    @FXML private TableColumn<Subject, String> subjectNameColumn;

    @FXML private TextField subjectCodeField;
    @FXML private TextField subjectNameField;
    @FXML private TextField subjectRenameField;

    @FXML private ComboBox<StudySpace> slotSpaceBox;
    @FXML private ListView<AvailabilitySlot> slotList;
    @FXML private ComboBox<DayOfWeek> slotDayBox;
    @FXML private TextField slotStartField;
    @FXML private TextField slotEndField;
    @FXML private DatePicker bulkFromPicker;
    @FXML private DatePicker bulkToPicker;
    @FXML private TextField bulkStartField;
    @FXML private TextField bulkEndField;

    @FXML private TableView<Reservation> reservationsTable;
    @FXML private TableColumn<Reservation, String> reservationSpaceColumn;
    @FXML private TableColumn<Reservation, String> reservationUserColumn;
    @FXML private TableColumn<Reservation, String> reservationRequestColumn;
    @FXML private TableColumn<Reservation, String> reservationDateColumn;
    @FXML private TableColumn<Reservation, String> reservationWindowColumn;
    @FXML private TableColumn<Reservation, String> reservationStatusColumn;

    public AdminDashboardController(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        User admin = navigator.getSession().requireUser();
        sidebar.bind(navigator, admin.getRole(), SceneNavigator.ADMIN_DASHBOARD);

        spaceTypeBox.getItems().setAll(SpaceType.values());

        bindSpaceColumns();
        bindUserColumns();
        bindSubjectColumns();
        bindReservationColumns();

        // Clicking a row is how a space is chosen for editing; an empty selection is normal
        // at start-up, so the form simply stays blank.
        spacesTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, selected) -> fillSpaceForm(selected));

        refreshSpaces();
        refreshUsers();
        refreshSubjects();
        refreshReservations();
        refreshCards(admin);

        // Day 10: a space's weekly opening hours. The defaults are the common case, so the
        // admin normally only has to pick the two dates.
        slotDayBox.getItems().setAll(DayOfWeek.values());
        slotStartField.setText("09:00");
        slotEndField.setText("17:00");
        bulkStartField.setText("09:00");
        bulkEndField.setText("17:00");
        bulkFromPicker.setValue(LocalDate.now());
        bulkToPicker.setValue(LocalDate.now().plusDays(6));
        slotList.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(AvailabilitySlot slot, boolean empty) {
                super.updateItem(slot, empty);
                setText(empty || slot == null ? null : MentorService.describe(slot));
            }
        });
        refreshSlots();
    }

    // ------------------------------------------------------------------ spaces

    @FXML
    private void onRegisterSpace() {
        run(() -> spaceService.createSpace(
                        spaceNameField.getText(),
                        spaceLocationField.getText(),
                        InputValidator.requireNumber(spaceCapacityField.getText()),
                        requireSpaceType()),
                this::refreshSpaces,
                "Space registered.");
    }

    @FXML
    private void onSaveSpace() {
        StudySpace selected = spacesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select a space in the list first.");
            return;
        }
        run(() -> spaceService.updateSpace(selected,
                        spaceNameField.getText(),
                        spaceLocationField.getText(),
                        InputValidator.requireNumber(spaceCapacityField.getText()),
                        requireSpaceType()),
                this::refreshSpaces,
                "Space updated.");
    }

    @FXML
    private void onDeactivateSpace() {
        changeSpaceActive(false, "Space deactivated.");
    }

    @FXML
    private void onReactivateSpace() {
        changeSpaceActive(true, "Space reactivated.");
    }

    @FXML
    private void onRemoveSpace() {
        StudySpace selected = spacesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select a space in the list first.");
            return;
        }
        run(() -> spaceService.removeSpace(selected), this::refreshSpaces, "Space removed.");
    }

    // ------------------------------------------------------------------ space windows (D10)

    @FXML
    private void onSlotSpaceChanged() {
        refreshSlots();
    }

    @FXML
    private void onAddSpaceSlot() {
        StudySpace space = requireSlotSpace();
        if (space == null) {
            return;
        }
        DayOfWeek day = slotDayBox.getValue();
        if (day == null) {
            notification.showError("Choose a day first.");
            return;
        }
        run(() -> spaceService.addSlot(space, day,
                        InputValidator.requireTime(slotStartField.getText()),
                        InputValidator.requireTime(slotEndField.getText())),
                this::refreshSlots,
                "Window added.");
    }

    @FXML
    private void onRemoveSpaceSlot() {
        StudySpace space = requireSlotSpace();
        if (space == null) {
            return;
        }
        AvailabilitySlot selected = slotList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select a window in the list first.");
            return;
        }
        run(() -> {
                    if (!spaceService.removeSlot(space, selected)) {
                        throw new IllegalArgumentException("That window is no longer open.");
                    }
                },
                this::refreshSlots,
                "Window removed.");
    }

    @FXML
    private void onBulkAddSlots() {
        StudySpace space = requireSlotSpace();
        if (space == null) {
            return;
        }
        try {
            int added = spaceService.addWeekdaySlots(space,
                    InputValidator.requireDate(bulkFromPicker.getValue()),
                    InputValidator.requireDate(bulkToPicker.getValue()),
                    InputValidator.requireTime(bulkStartField.getText()),
                    InputValidator.requireTime(bulkEndField.getText()));
            refreshSlots();
            // "Nothing new" is an answer, not a failure: asking twice for the same week is a
            // reasonable thing to do, and an error banner would call it a mistake.
            notification.showSuccess(added == 0
                    ? "Those windows were already open — nothing new to add."
                    : added + (added == 1 ? " window added." : " windows added."));
        } catch (RuntimeException refusal) {
            notification.showError(refusal.getMessage());
        }
    }

    // ------------------------------------------------------------------ users

    @FXML
    private void onDeactivateUser() {
        changeUserActive(false, "Account deactivated.");
    }

    @FXML
    private void onReactivateUser() {
        changeUserActive(true, "Account reactivated.");
    }

    // ------------------------------------------------------------------ subjects

    @FXML
    private void onAddSubject() {
        run(() -> adminService.addSubject(subjectCodeField.getText(), subjectNameField.getText()),
                () -> {
                    refreshSubjects();
                    subjectCodeField.clear();
                    subjectNameField.clear();
                },
                "Subject added to the catalogue.");
    }

    @FXML
    private void onRenameSubject() {
        Subject selected = subjectsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select a subject in the list first.");
            return;
        }
        run(() -> adminService.renameSubject(selected.getCode(), subjectRenameField.getText()),
                this::refreshSubjects,
                "Subject renamed.");
    }

    // ------------------------------------------------------------------ wiring

    private void bindSpaceColumns() {
        spaceNameColumn.setCellValueFactory(cell -> text(cell.getValue().getName()));
        spaceLocationColumn.setCellValueFactory(cell -> text(cell.getValue().getLocation()));
        spaceCapacityColumn.setCellValueFactory(
                cell -> new SimpleIntegerProperty(cell.getValue().getCapacity()));
        spaceTypeColumn.setCellValueFactory(
                cell -> text(cell.getValue().getType() == SpaceType.CLASSROOM
                        ? "Classroom" : "Huddle space"));
        spaceActiveColumn.setCellValueFactory(
                cell -> text(cell.getValue().isActive() ? "Active" : "Retired"));
    }

    private void bindUserColumns() {
        userUsernameColumn.setCellValueFactory(cell -> text(cell.getValue().getUsername()));
        userNameColumn.setCellValueFactory(cell -> text(cell.getValue().getFullName()));
        userRoleColumn.setCellValueFactory(cell -> text(cell.getValue().roleLabel()));
        userEmailColumn.setCellValueFactory(cell -> text(cell.getValue().getEmail()));
        userActiveColumn.setCellValueFactory(
                cell -> text(cell.getValue().isActive() ? "Active" : "Inactive"));
    }

    private void bindSubjectColumns() {
        subjectCodeColumn.setCellValueFactory(cell -> text(cell.getValue().getCode()));
        subjectNameColumn.setCellValueFactory(cell -> text(cell.getValue().getName()));
    }

    private void bindReservationColumns() {
        reservationSpaceColumn.setCellValueFactory(cell -> {
            StudySpace space = reservationService.findSpace(cell.getValue().getSpaceId());
            return text(space == null ? cell.getValue().getSpaceId() : space.getName());
        });
        reservationUserColumn.setCellValueFactory(
                cell -> text(requestService.nameOf(cell.getValue().getReservedById())));
        reservationRequestColumn.setCellValueFactory(
                cell -> text(cell.getValue().getRequestId()));
        reservationDateColumn.setCellValueFactory(
                cell -> text(cell.getValue().getDate().toString()));
        reservationWindowColumn.setCellValueFactory(cell -> text(
                String.format("%02d:%02d", cell.getValue().getStart().getHour(),
                        cell.getValue().getStart().getMinute())
                        + "–"
                        + String.format("%02d:%02d", cell.getValue().getEnd().getHour(),
                        cell.getValue().getEnd().getMinute())));
        reservationStatusColumn.setCellValueFactory(
                cell -> text(cell.getValue().isActive() ? "Active" : "Cancelled"));
    }

    private void refreshReservations() {
        reservationsTable.getItems().setAll(reservationService.listAll());
    }

    /** The admin's four counts (D17); the same card layout as the other two dashboards. */
    private void refreshCards(User admin) {
        cardsBox.getChildren().clear();
        for (DashboardService.Card card : dashboardService.cardsFor(admin)) {
            VBox box = new VBox(2);
            box.getStyleClass().add("stat-card");
            box.setPrefWidth(150);

            Label value = new Label(card.value());
            value.getStyleClass().add("stat-value");
            Label label = new Label(card.label());
            label.getStyleClass().add("stat-label");
            label.setWrapText(true);
            Label hint = new Label(card.hint());
            hint.getStyleClass().add("hint-label");
            hint.setWrapText(true);

            box.getChildren().addAll(value, label, hint);
            cardsBox.getChildren().add(box);
        }
    }

    private void refreshSpaces() {
        spacesTable.getItems().setAll(spaceService.listSpaces());
        refreshSpaceChoices();
    }

    /** Keeps the window editor's space list in step, and its selection on the same space. */
    private void refreshSpaceChoices() {
        StudySpace selected = slotSpaceBox.getValue();
        slotSpaceBox.getItems().setAll(spaceService.listSpaces());
        if (selected != null) {
            for (StudySpace space : slotSpaceBox.getItems()) {
                if (space.getId().equals(selected.getId())) {
                    slotSpaceBox.setValue(space);
                    break;
                }
            }
        }
        refreshSlots();
    }

    private void refreshSlots() {
        StudySpace space = slotSpaceBox.getValue();
        if (space == null) {
            slotList.getItems().clear();
        } else {
            slotList.getItems().setAll(spaceService.listSlotsFor(space));
        }
    }

    private StudySpace requireSlotSpace() {
        StudySpace space = slotSpaceBox.getValue();
        if (space == null) {
            notification.showError("Choose a space first.");
        }
        return space;
    }

    private void refreshUsers() {
        usersTable.getItems().setAll(adminService.listUsers());
    }

    private void refreshSubjects() {
        subjectsTable.getItems().setAll(adminService.listSubjects());
    }

    private void fillSpaceForm(StudySpace space) {
        if (space == null) {
            return;
        }
        spaceNameField.setText(space.getName());
        spaceLocationField.setText(space.getLocation());
        spaceCapacityField.setText(Integer.toString(space.getCapacity()));
        spaceTypeBox.setValue(space.getType());
    }

    private void changeSpaceActive(boolean active, String successMessage) {
        StudySpace selected = spacesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select a space in the list first.");
            return;
        }
        run(() -> spaceService.setActive(selected, active), this::refreshSpaces, successMessage);
    }

    private void changeUserActive(boolean active, String successMessage) {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            notification.showError("Select an account in the list first.");
            return;
        }
        run(() -> adminService.setActive(selected, active), this::refreshUsers, successMessage);
    }

    private SpaceType requireSpaceType() {
        SpaceType type = spaceTypeBox.getValue();
        if (type == null) {
            throw new IllegalArgumentException("Choose whether the space is a classroom or a huddle space.");
        }
        return type;
    }

    /**
     * One place for "make the change, re-read what was stored, say what happened".
     *
     * <p>A refusal is shown in the banner and nothing is refreshed, so the table keeps
     * showing the store rather than the text that was typed.
     */
    private void run(Runnable change, Runnable refresh, String successMessage) {
        try {
            change.run();
            refresh.run();
            notification.showSuccess(successMessage);
        } catch (IllegalArgumentException | IllegalStateException refused) {
            notification.showError(refused.getMessage());
        } catch (RuntimeException failure) {
            notification.showError(failure.getMessage());
        }
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
}

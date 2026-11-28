package edu.sit.tutoring.ui.controller;

import edu.sit.tutoring.model.StudySpace;
import edu.sit.tutoring.model.Subject;
import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.SpaceType;
import edu.sit.tutoring.service.AdminService;
import edu.sit.tutoring.service.StudySpaceService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.ui.component.NotificationComponent;
import edu.sit.tutoring.ui.component.Sidebar;
import edu.sit.tutoring.util.InputValidator;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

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

    @FXML private Sidebar sidebar;
    @FXML private NotificationComponent notification;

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

        // Clicking a row is how a space is chosen for editing; an empty selection is normal
        // at start-up, so the form simply stays blank.
        spacesTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, selected) -> fillSpaceForm(selected));

        refreshSpaces();
        refreshUsers();
        refreshSubjects();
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

    private void refreshSpaces() {
        spacesTable.getItems().setAll(spaceService.listSpaces());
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

package edu.sit.tutoring.ui.controller;

import java.util.Arrays;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.service.AuthService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.util.InputValidator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Register screen. The role choice is a {@link UserRole}, not a display string, so the value
 * handed to the service cannot drift from the enum by a typo — the wording lives in
 * {@link #label(UserRole)} alone.
 *
 * <p>Every field rule and every sentence comes from {@link InputValidator} (D7); this class
 * only decides which rules apply to the chosen role and shows what comes back. The service
 * checks the same text again, because a form is a convenience, not a boundary.
 */
public final class RegisterController {

    private final SceneNavigator navigator;
    private final AuthService authService;

    @FXML private TextField fullNameField;
    @FXML private TextField emailField;
    @FXML private TextField usernameField;
    @FXML private TextField programField;
    @FXML private TextField yearField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<UserRole> roleBox;
    @FXML private VBox studentFields;
    @FXML private VBox mentorFields;
    @FXML private Label errorLabel;

    public RegisterController(SceneNavigator navigator) {
        this.navigator = navigator;
        this.authService = new AuthService();
    }

    @FXML
    private void initialize() {
        // Administrators are not self-service (see AuthService.register), so the list has the
        // two roles a person may actually pick.
        roleBox.getItems().setAll(UserRole.STUDENT, UserRole.PEER_MENTOR);
        roleBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(UserRole role) {
                return role == null ? "" : label(role);
            }

            @Override
            public UserRole fromString(String text) {
                // Read-only combo: the value is always chosen from the list.
                return null;
            }
        });
        roleBox.getSelectionModel().select(UserRole.STUDENT);
        applyRole();
    }

    @FXML
    private void onRoleChanged() {
        applyRole();
    }

    @FXML
    private void onCreateAccount() {
        UserRole role = roleBox.getValue() == null ? UserRole.STUDENT : roleBox.getValue();

        char[] password = passwordField.getText().toCharArray();
        char[] confirmation = confirmPasswordField.getText().toCharArray();
        try {
            InputValidator.Form form = InputValidator.form()
                    .text(fullNameField.getText(), InputValidator.NAME_REQUIRED)
                    .email(emailField.getText())
                    .username(usernameField.getText())
                    .password(password, confirmation);

            if (role == UserRole.STUDENT) {
                form.text(programField.getText(), InputValidator.PROGRAM_REQUIRED)
                        .year(yearField.getText());
            }

            if (!form.isValid()) {
                // Every problem at once: fixing one field only to be told about the next one is
                // the thing people complain about on a form this size.
                showError(form.summary());
                return;
            }

            // The form has just accepted this text, so the parse cannot fail here.
            int yearOfStudy = role == UserRole.STUDENT
                    ? InputValidator.yearOfStudy(yearField.getText())
                    : 0;

            User user = authService.register(
                    fullNameField.getText(),
                    usernameField.getText(),
                    emailField.getText(),
                    password,
                    role,
                    role == UserRole.STUDENT ? programField.getText() : "",
                    yearOfStudy);

            clearForm();
            // Registering signs the person in: the account exists now, and making them type the
            // same password again on the next screen would be busywork.
            navigator.getSession().start(user);
            navigator.goToDashboard(user.getRole());
        } catch (IllegalArgumentException rejected) {
            // What is left here is the store's answer — a taken username — written for the
            // banner too.
            showError(rejected.getMessage());
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
        }
    }

    @FXML
    private void onBackToSignIn() {
        navigator.goTo(SceneNavigator.LOGIN, SceneNavigator.APP_TITLE);
    }

    /** Hides the unused role group outright so it takes no vertical space in the card. */
    private void applyRole() {
        boolean mentor = UserRole.PEER_MENTOR.equals(roleBox.getValue());
        studentFields.setVisible(!mentor);
        studentFields.setManaged(!mentor);
        mentorFields.setVisible(mentor);
        mentorFields.setManaged(mentor);
    }

    /**
     * Wipes the password fields after a successful registration. The account is created at
     * this point, so keeping the plaintext on screen for the next person at the machine is
     * the only thing it could still do.
     */
    private void clearForm() {
        passwordField.clear();
        confirmPasswordField.clear();
        clearError();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
    }

    private static String label(UserRole role) {
        switch (role) {
            case STUDENT:
                return "Student";
            case PEER_MENTOR:
                return "Peer mentor";
            case ADMINISTRATOR:
                return "Administrator";
            default:
                return role.name();
        }
    }
}

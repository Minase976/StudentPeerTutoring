package edu.sit.tutoring.ui.controller;

import java.util.Arrays;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.model.enums.UserRole;
import edu.sit.tutoring.service.AuthService;
import edu.sit.tutoring.ui.SceneNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Register screen. The role choice is a {@link UserRole}, not a display string, so the
 * value handed to the service cannot drift from the enum by a typo — the wording lives in
 * {@link #label(UserRole)} alone.
 *
 * <p>Only presentation checks happen here: fields present, the two passwords match, the
 * year is a number. Rules about usernames, password length and duplicates belong to
 * {@link AuthService}, and the field-by-field version of the same checks is Day 7's job.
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
        if (fullNameField.getText().isBlank() || emailField.getText().isBlank()
                || usernameField.getText().isBlank() || passwordField.getText().isBlank()) {
            showError("Fill in every field before continuing.");
            return;
        }

        // Matching two inputs is presentation work; real password rules stay in the service.
        if (!passwordField.getText().equals(confirmPasswordField.getText())) {
            showError("The two passwords do not match.");
            return;
        }

        UserRole role = roleBox.getValue() == null ? UserRole.STUDENT : roleBox.getValue();
        int yearOfStudy = 0;
        if (role == UserRole.STUDENT) {
            try {
                yearOfStudy = Integer.parseInt(yearField.getText().trim());
            } catch (NumberFormatException notANumber) {
                showError("Enter your year of study as a number, e.g. 2.");
                return;
            }
        }

        char[] password = passwordField.getText().toCharArray();
        try {
            User user = authService.register(
                    fullNameField.getText().trim(),
                    usernameField.getText().trim(),
                    emailField.getText().trim(),
                    password,
                    role,
                    role == UserRole.STUDENT ? programField.getText().trim() : "",
                    yearOfStudy);

            clearForm();
            navigator.goToDashboard(user.getRole());
        } catch (IllegalArgumentException rejected) {
            // The service's messages are written for the banner ("That username is already
            // taken."), so they are shown as they are. Day 7 routes them to the field instead.
            showError(rejected.getMessage());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    @FXML
    private void onBackToSignIn() {
        navigator.goTo(SceneNavigator.LOGIN, "Student Peer Tutoring");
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
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
    }

    private static String label(UserRole role) {
        return switch (role) {
            case STUDENT -> "Student";
            case PEER_MENTOR -> "Peer mentor";
            case ADMINISTRATOR -> "Administrator";
        };
    }
}

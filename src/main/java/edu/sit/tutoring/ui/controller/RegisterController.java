package edu.sit.tutoring.ui.controller;

import edu.sit.tutoring.ui.SceneNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Register screen. The role choice swaps one role-specific field group for the other;
 * no account is created yet, because persistence and password hashing land on Days 5-7.
 */
public final class RegisterController {

    private static final String STUDENT = "Student";
    private static final String MENTOR = "Peer mentor";

    private final SceneNavigator navigator;

    @FXML private TextField fullNameField;
    @FXML private TextField emailField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> roleBox;
    @FXML private VBox studentFields;
    @FXML private VBox mentorFields;
    @FXML private Label errorLabel;

    public RegisterController(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        roleBox.getItems().setAll(STUDENT, MENTOR);
        roleBox.getSelectionModel().select(STUDENT);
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

        showError("Account creation is not connected yet — it arrives with the data layer on Day 7.");
    }

    @FXML
    private void onBackToSignIn() {
        navigator.goTo(SceneNavigator.LOGIN, "Student Peer Tutoring");
    }

    /** Hides the unused role group outright so it takes no vertical space in the card. */
    private void applyRole() {
        boolean mentor = MENTOR.equals(roleBox.getValue());
        studentFields.setVisible(!mentor);
        studentFields.setManaged(!mentor);
        mentorFields.setVisible(mentor);
        mentorFields.setManaged(mentor);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }
}

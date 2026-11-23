package edu.sit.tutoring.ui.controller;

import edu.sit.tutoring.ui.SceneNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Login screen. Presence checks only — credential verification belongs to the account
 * service (architecture rule 1), which arrives on Day 6.
 */
public final class LoginController {

    private final SceneNavigator navigator;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    public LoginController(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    @FXML
    private void onSignIn() {
        if (usernameField.getText().isBlank() || passwordField.getText().isBlank()) {
            showError("Enter your username and password.");
            return;
        }

        showError("Sign-in is not connected yet — the account service arrives on Day 6.");
    }

    @FXML
    private void onCreateAccount() {
        navigator.goTo(SceneNavigator.REGISTER, "Create account");
    }

    /** The inline banner, never a print to stdout (project convention). */
    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }
}

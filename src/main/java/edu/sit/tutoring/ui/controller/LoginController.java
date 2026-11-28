package edu.sit.tutoring.ui.controller;

import java.util.Arrays;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.service.AuthService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.util.InvalidLoginException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Login screen. It collects two values, asks {@link AuthService} and reacts: nothing is
 * hashed, compared or looked up here (architecture rule 1).
 */
public final class LoginController {

    private final SceneNavigator navigator;
    private final AuthService authService;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    public LoginController(SceneNavigator navigator) {
        this.navigator = navigator;
        this.authService = new AuthService();
    }

    @FXML
    private void onSignIn() {
        // The field hands over a String, which cannot be wiped; the copy the service uses is
        // a char[] so this method can at least clear that one.
        char[] password = passwordField.getText().toCharArray();
        try {
            User user = authService.login(usernameField.getText(), password);
            clearError();
            // Clearing on success too: the form is rebuilt on every visit, but the stage keeps
            // the old root alive until it is replaced, and a password should not sit in it.
            passwordField.clear();
            navigator.goToDashboard(user.getRole());
        } catch (InvalidLoginException failure) {
            // Every cause carries the same message, so the banner cannot tell an attacker
            // whether the username exists.
            passwordField.clear();
            passwordField.requestFocus();
            showError(failure.getMessage());
        } finally {
            Arrays.fill(password, '\0');
        }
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

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
    }
}

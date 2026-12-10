package edu.sit.tutoring.ui.controller;

import java.util.Arrays;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.service.AuthService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.util.InputValidator;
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
    private void initialize() {
        // Startup reported unreadable rows into the session; this is the first screen that
        // can say so, and saying it once is enough.
        int skipped = navigator.getSession().takeSkippedRows();
        if (skipped > 0) {
            showError(skipped + (skipped == 1 ? " row" : " rows")
                    + " in data/ could not be read and were skipped. The previous file is"
                    + " kept as a .bak copy.");
        }
    }

    @FXML
    private void onSignIn() {
        // An empty form is a form problem, so it gets the validator's sentence; the neutral
        // login message is reserved for an actual attempt, where it must not say which half
        // was wrong.
        if (InputValidator.textProblem(usernameField.getText(),
                InputValidator.CREDENTIALS_REQUIRED) != null
                || passwordField.getText().isEmpty()) {
            showError(InputValidator.CREDENTIALS_REQUIRED);
            passwordField.requestFocus();
            return;
        }

        // The field hands over a String, which cannot be wiped; the copy the service uses is
        // a char[] so this method can at least clear that one.
        char[] password = passwordField.getText().toCharArray();
        try {
            User user = authService.login(usernameField.getText(), password);
            clearError();
            // Clearing on success too: the form is rebuilt on every visit, but the stage keeps
            // the old root alive until it is replaced, and a password should not sit in it.
            passwordField.clear();
            // The session starts only after the password has been verified; the guard in
            // SceneNavigator reads it for every screen from here on.
            navigator.getSession().start(user);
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

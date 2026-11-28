package edu.sit.tutoring.ui.controller;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.ui.component.NotificationComponent;
import edu.sit.tutoring.ui.component.Sidebar;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/**
 * The shell behind all three dashboards: a sidebar for the signed-in role, a place for the
 * banner, and who is signed in.
 *
 * <p>One controller serves three FXML files because, until Day 9 (admin) and Day 17 (student,
 * mentor), the screens differ only in their heading — and a heading is not worth three copies
 * of the same wiring. Each file still names its own dashboard, so the person always knows
 * where they are.
 */
public final class DashboardController {

    private final SceneNavigator navigator;

    @FXML private Sidebar sidebar;
    @FXML private Label greetingLabel;

    /**
     * The banner slot. The dashboards have nothing to report yet; the screens from Day 8
     * onwards host the same component and call {@code showError}/{@code showSuccess} on it.
     */
    @FXML private NotificationComponent notification;

    public DashboardController(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        // Reached only through the guard, so a dashboard without a user is a broken build,
        // not an empty state.
        User user = navigator.getSession().requireUser();
        greetingLabel.setText("Signed in as " + user.getFullName() + " · " + user.roleLabel());
        sidebar.bind(navigator, user.getRole(), SceneNavigator.dashboardRoute(user.getRole()));
    }
}

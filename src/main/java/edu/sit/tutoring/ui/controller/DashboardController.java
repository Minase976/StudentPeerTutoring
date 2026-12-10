package edu.sit.tutoring.ui.controller;

import edu.sit.tutoring.model.User;
import edu.sit.tutoring.service.DashboardService;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.ui.component.NotificationComponent;
import edu.sit.tutoring.ui.component.Sidebar;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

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
    private final DashboardService dashboardService = new DashboardService();

    @FXML private Sidebar sidebar;
    @FXML private Label greetingLabel;
    @FXML private FlowPane cardsBox;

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
        showCards(user);
    }

    /**
     * The cards are built here rather than in three FXML files: the only difference between
     * the roles is the list the service returns, and three copies of the same boxes would be
     * three places to change a style.
     */
    private void showCards(User user) {
        cardsBox.getChildren().clear();
        for (DashboardService.Card card : dashboardService.cardsFor(user)) {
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
}

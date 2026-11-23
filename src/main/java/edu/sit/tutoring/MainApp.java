package edu.sit.tutoring;

import edu.sit.tutoring.ui.SceneNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * JavaFX entry point. It owns the window and nothing else: every screen is loaded
 * through {@link SceneNavigator}, which is the only class allowed to touch FXML.
 */
public class MainApp extends Application {

    private static final String APP_TITLE = "Student Peer Tutoring";

    @Override
    public void start(Stage stage) {
        stage.setMinWidth(1024);
        stage.setMinHeight(720);

        new SceneNavigator(stage).goTo(SceneNavigator.LOGIN, APP_TITLE);
    }

    public static void main(String[] args) {
        launch(args);
    }
}

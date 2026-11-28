package edu.sit.tutoring;

import edu.sit.tutoring.data.DataManager;
import edu.sit.tutoring.ui.SceneNavigator;
import edu.sit.tutoring.ui.SessionContext;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * JavaFX entry point. It owns the window and nothing else: every screen is loaded
 * through {@link SceneNavigator}, which is the only class allowed to touch FXML.
 */
public class MainApp extends Application {

    /**
     * Owned here, so it lasts exactly as long as the window. Logging out clears this one
     * instance; there is no other copy of "who is signed in" for the guard to be fooled by.
     */
    private final SessionContext session = new SessionContext();

    @Override
    public void start(Stage stage) {
        stage.setMinWidth(1024);
        stage.setMinHeight(720);

        // Creates data/ on a first run before any screen can need it (Day 4). Day 5 replaces
        // the empty skeleton with the six CSV loads.
        DataManager.getInstance().loadAll();

        new SceneNavigator(stage, session).goTo(SceneNavigator.LOGIN, SceneNavigator.APP_TITLE);
    }

    public static void main(String[] args) {
        launch(args);
    }
}

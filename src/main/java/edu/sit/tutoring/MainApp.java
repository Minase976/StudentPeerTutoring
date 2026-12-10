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

        // Creates data/ on a first run before any screen can need it (Day 4) and reads the
        // six files (Day 5). Seeding happens only when there is nothing to lose (Day 18).
        // loadAll returns the number of unreadable rows; the login screen's banner reports
        // it, because no screen is attached yet at this point.
        DataManager manager = DataManager.getInstance();
        int skippedRows = manager.loadAll();
        manager.seedIfEmpty();

        new SceneNavigator(stage, session).goTo(SceneNavigator.LOGIN, SceneNavigator.APP_TITLE);
        if (skippedRows > 0) {
            // A hand-edited file must not stop the app (R4), but silence would hide that
            // something was dropped — so the count is carried into the session for the
            // login screen to show once.
            session.noteSkippedRows(skippedRows);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

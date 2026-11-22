package edu.sit.tutoring;

import java.io.IOException;
import java.net.URL;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * JavaFX application. On Day 1 it only loads the login screen; navigation moves into
 * {@code ui/SceneNavigator} on Day 2.
 */
public class MainApp extends Application {

    private static final String APP_TITLE = "Student Peer Tutoring";
    private static final String FIRST_SCREEN = "/fxml/auth/login.fxml";
    private static final double WIDTH = 900;
    private static final double HEIGHT = 600;

    @Override
    public void start(Stage stage) throws IOException {
        URL screen = MainApp.class.getResource(FIRST_SCREEN);
        if (screen == null) {
            // Failing loudly here is deliberate: a missing FXML is a broken build, not a
            // cosmetic problem, and a silent blank window costs an hour to diagnose.
            throw new IOException("FXML not found on the classpath: " + FIRST_SCREEN);
        }

        Parent root = new FXMLLoader(screen).load();
        Scene scene = new Scene(root, WIDTH, HEIGHT);

        stage.setTitle(APP_TITLE);
        stage.setMinWidth(1024);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

package edu.sit.tutoring.ui;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

import edu.sit.tutoring.ui.theme.ThemeManager;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * The only place in the application that loads FXML (architecture rule 4).
 *
 * <p>Controllers ask for a screen by its route constant; they never build a loader,
 * never see a {@code Parent} and never set the stage title themselves. Keeping this
 * in one class is what makes the "no FXMLLoader outside here" rule checkable with a
 * single grep.
 */
public final class SceneNavigator {

    /** Routes. Kept here so no FXML path is written as a string literal anywhere else. */
    public static final String LOGIN = "/fxml/auth/login.fxml";
    public static final String REGISTER = "/fxml/auth/register.fxml";
    public static final String STUDENT_DASHBOARD = "/fxml/dashboard/student-dashboard.fxml";
    /** Day 4 shell; the sidebar link that reaches it is added on Day 8. */
    public static final String PROFILE = "/fxml/profile/profile.fxml";

    private static final double WIDTH = 900;
    private static final double HEIGHT = 600;

    private final Stage stage;

    /** Created once so that navigating swaps the root of one scene instead of stacking stages. */
    private Scene scene;

    public SceneNavigator(Stage stage) {
        this.stage = Objects.requireNonNull(stage, "stage");
    }

    /**
     * Loads {@code fxmlPath} and makes it the visible screen.
     *
     * <p>Each call builds a fresh view on purpose: a cached root would keep the previous
     * controller instance alive, so a login form revisited after a failed attempt would
     * still hold the old text and error message.
     */
    public void goTo(String fxmlPath, String title) {
        Parent root = load(fxmlPath);

        if (scene == null) {
            scene = new Scene(root, WIDTH, HEIGHT);
            ThemeManager.applyTo(scene);
            stage.setScene(scene);
        } else {
            scene.setRoot(root);
        }

        stage.setTitle(title);
        if (!stage.isShowing()) {
            stage.show();
        }
    }

    private Parent load(String fxmlPath) {
        URL resource = SceneNavigator.class.getResource(fxmlPath);
        if (resource == null) {
            // Same reasoning as MainApp on Day 1: a missing FXML is a broken build and a
            // blank window tells nobody why, so it fails loudly and by name.
            throw new IllegalStateException("FXML not found on the classpath: " + fxmlPath);
        }

        FXMLLoader loader = new FXMLLoader(resource);
        loader.setControllerFactory(this::createController);
        try {
            return loader.load();
        } catch (IOException cause) {
            throw new IllegalStateException("Cannot load " + fxmlPath, cause);
        }
    }

    /**
     * Controllers that need to navigate declare a {@code SceneNavigator} constructor
     * parameter; the rest keep the default constructor. This is why no controller needs
     * a static reference to the stage or a global singleton.
     */
    private Object createController(Class<?> type) {
        try {
            return type.getConstructor(SceneNavigator.class).newInstance(this);
        } catch (NoSuchMethodException noInjectionConstructor) {
            try {
                return type.getConstructor().newInstance();
            } catch (ReflectiveOperationException cause) {
                throw new IllegalStateException("No usable constructor on " + type.getName(), cause);
            }
        } catch (ReflectiveOperationException cause) {
            throw new IllegalStateException("Cannot create controller " + type.getName(), cause);
        }
    }
}

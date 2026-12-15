package edu.sit.tutoring.ui.component;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/**
 * "Write a short message, then send or cancel."
 *
 * <p>A dialog is built here rather than in an FXML file for the same reason as the other
 * components: the one loader in the application is {@code SceneNavigator} (rule 4). It is a
 * real dialog rather than a screen because the message belongs to one action — a screen
 * would lose the match the person just chose.
 *
 * <p>{@link #ask} returns {@code null} when the dialog is cancelled, so the caller cannot
 * mistake "closed the window" for "sent an empty message".
 */
public final class MessageDialog {

    private MessageDialog() {
    }

    /** @return the typed message, or {@code null} when the dialog was cancelled */
    public static String ask(String header, String content, int maxLength) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Send request");
        dialog.setHeaderText(header);

        TextArea area = new TextArea(content);
        area.setWrapText(true);
        area.setPrefRowCount(4);
        area.setPromptText("What do you need help with?");

        Label counter = new Label("0 / " + maxLength + " characters");
        counter.getStyleClass().add("hint-label");
        area.textProperty().addListener((observable, oldText, newText) -> {
            // Trim here, not on send: a length limit the person only meets after clicking is
            // a limit they cannot see.
            if (newText.length() > maxLength) {
                area.setText(oldText);
                return;
            }
            counter.setText(newText.length() + " / " + maxLength + " characters");
        });

        VBox box = new VBox(8, area, counter);
        box.setPadding(new Insets(8, 0, 0, 0));
        dialog.getDialogPane().setContent(box);

        ButtonType send = new ButtonType("Send", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(send, cancel);

        dialog.setResultConverter(button -> button == send ? area.getText() : null);
        java.util.Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            return result.get();
        }
        return null;
    }
}

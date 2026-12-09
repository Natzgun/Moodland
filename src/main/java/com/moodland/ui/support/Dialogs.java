package com.moodland.ui.support;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Native-looking dialogs that follow the application theme. */
public final class Dialogs {

    private Dialogs() {
    }

    public static boolean confirm(Node owner, String title, String message, String confirmText) {
        var confirm = new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE);
        var alert = alert(owner, Alert.AlertType.CONFIRMATION, title, message);
        alert.getButtonTypes().setAll(new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE), confirm);
        return alert.showAndWait().filter(confirm::equals).isPresent();
    }

    public static void info(Node owner, String title, String message) {
        alert(owner, Alert.AlertType.INFORMATION, title, message).showAndWait();
    }

    private static Alert alert(Node owner, Alert.AlertType type, String title, String message) {
        var alert = new Alert(type);
        Window window = owner.getScene() == null ? null : owner.getScene().getWindow();
        alert.initOwner(window);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        if (owner.getScene() != null) {
            alert.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        }
        alert.getDialogPane().setMinWidth(460);
        return alert;
    }
}

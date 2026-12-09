package com.moodland.ui.support;

import atlantafx.base.theme.Styles;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

/** Small factory of consistently styled nodes. */
public final class Ui {

    private Ui() {
    }

    public static Label label(String text, String... styleClasses) {
        var label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        return label;
    }

    public static Label wrapped(String text, String... styleClasses) {
        var label = label(text, styleClasses);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    public static Label title(String text) {
        return label(text, "page-title");
    }

    public static Label subtitle(String text) {
        return wrapped(text, Styles.TEXT_MUTED);
    }

    public static Label sectionTitle(String text) {
        return label(text, "section-title");
    }

    public static VBox card(Node... children) {
        var card = new VBox(children);
        card.getStyleClass().add("card");
        return card;
    }

    public static Label badge(String text, String variant) {
        var badge = label(text, "badge", variant);
        badge.setMinWidth(Region.USE_PREF_SIZE);
        return badge;
    }

    public static FontIcon icon(Ikon ikon, int size) {
        var icon = new FontIcon(ikon);
        icon.setIconSize(size);
        return icon;
    }

    public static Button button(String text, Ikon ikon, Runnable action, String... styleClasses) {
        var button = new Button(text, ikon == null ? null : icon(ikon, 16));
        button.getStyleClass().addAll(styleClasses);
        button.setOnAction(_ -> action.run());
        return button;
    }

    public static Button iconButton(Ikon ikon, String tooltip, Runnable action) {
        var button = button(null, ikon, action, Styles.BUTTON_ICON, Styles.FLAT);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    public static ImageView pixel(Image image, double size) {
        var view = new ImageView(image);
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setSmooth(false);
        view.setPreserveRatio(true);
        return view;
    }

    public static ImageView rounded(ImageView view, double radius) {
        var clip = new Rectangle(view.getFitWidth(), view.getFitHeight());
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        view.setClip(clip);
        return view;
    }

    public static Region spacer() {
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        VBox.setVgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    public static HBox row(double spacing, Node... children) {
        var row = new HBox(spacing, children);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    public static VBox column(double spacing, Node... children) {
        return new VBox(spacing, children);
    }

    /** Big friendly placeholder for empty lists. */
    public static VBox emptyState(Image image, String title, String text, Node... actions) {
        var box = new VBox(12, pixel(image, 72), label(title, Styles.TITLE_3), wrapped(text, Styles.TEXT_MUTED), row(8, actions));
        box.setAlignment(Pos.CENTER);
        ((HBox) box.getChildren().getLast()).setAlignment(Pos.CENTER);
        box.setPadding(new Insets(48));
        box.setMaxWidth(460);
        return box;
    }
}

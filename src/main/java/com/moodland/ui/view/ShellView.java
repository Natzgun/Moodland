package com.moodland.ui.view;

import atlantafx.base.controls.Notification;
import atlantafx.base.theme.Styles;
import com.moodland.ui.Session;
import com.moodland.ui.support.Notifier;
import com.moodland.ui.support.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Main window layout: sidebar navigation, content area and toast notifications. */
public final class ShellView implements Notifier, Navigator {

    private final Session session;
    private final Runnable onLogout;
    private final Consumer<Boolean> applyTheme;
    private final BorderPane root = new BorderPane();
    private final StackPane content = new StackPane();
    private final VBox toasts = new VBox(10);
    private final Map<Page, View> views = new EnumMap<>(Page.class);
    private final Map<Page, ToggleButton> navButtons = new EnumMap<>(Page.class);
    private final ToggleGroup navigation = new ToggleGroup();

    public ShellView(Session session, Runnable onLogout, Consumer<Boolean> applyTheme) {
        this.session = session;
        this.onLogout = onLogout;
        this.applyTheme = applyTheme;
        toasts.setAlignment(Pos.TOP_RIGHT);
        toasts.setPickOnBounds(false);
        toasts.setPadding(new Insets(18));
        toasts.setMaxWidth(420);
        StackPane.setAlignment(toasts, Pos.TOP_RIGHT);
        var center = new StackPane(content, toasts);
        center.getStyleClass().add("content-area");
        root.setLeft(sidebar());
        root.setCenter(center);
        session.start(this);
        go(Page.HOME);
    }

    public javafx.scene.Parent root() {
        return root;
    }

    @Override
    public void go(Page page) {
        var view = views.computeIfAbsent(page, this::create);
        navButtons.get(page).setSelected(true);
        content.getChildren().setAll(view.root());
        view.onShow();
        var fade = new FadeTransition(Duration.millis(180), view.root());
        fade.setFromValue(0.4);
        fade.setToValue(1);
        fade.play();
    }

    private View create(Page page) {
        return switch (page) {
            case HOME -> new HomeView(session, this);
            case LIBRARY -> new LibraryView(session);
            case MODPACKS -> new ModpacksView(session);
            case EXPLORE -> new ExploreView(session);
            case PERFORMANCE -> new PerformanceView(session);
            case SETTINGS -> new SettingsView(session, onLogout, applyTheme);
        };
    }

    private Node sidebar() {
        var textures = session.context().textures();
        var brand = Ui.row(10, Ui.pixel(textures.block("grass_block_side", 32), 30), Ui.label("Moodland", "sidebar-brand"));
        brand.setPadding(new Insets(4, 8, 18, 8));

        var nav = new VBox(4);
        for (var page : Page.values()) {
            var button = new ToggleButton(page.title(), Ui.pixel(textures.texture(page.texture(), 32), 22));
            button.getStyleClass().add("nav-button");
            button.setToggleGroup(navigation);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(_ -> go(page));
            navButtons.put(page, button);
            nav.getChildren().add(button);
        }
        navigation.selectedToggleProperty().addListener((_, previous, selected) -> {
            if (selected == null && previous != null) {
                previous.setSelected(true);
            }
        });

        var sidebar = new VBox(brand, nav, Ui.spacer(), connectionStatus(), userCard());
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(232);
        sidebar.setMinWidth(232);
        return sidebar;
    }

    private Node connectionStatus() {
        var dot = new Region();
        dot.getStyleClass().add("status-dot");
        var label = Ui.label("", "status-text");
        Runnable update = () -> {
            var loading = session.loadingLibrary().get();
            var online = session.online().get();
            label.setText(loading ? "Analizando biblioteca…" : online ? "Conectado a Modrinth" : "Modo sin conexión (caché)");
            dot.getStyleClass().removeAll("online", "offline", "loading");
            dot.getStyleClass().add(loading ? "loading" : online ? "online" : "offline");
        };
        session.online().addListener((_, _, _) -> update.run());
        session.loadingLibrary().addListener((_, _, _) -> update.run());
        update.run();
        var row = Ui.row(8, dot, label);
        row.setPadding(new Insets(8, 10, 12, 10));
        return row;
    }

    private Node userCard() {
        var holder = new StackPane();
        Runnable render = () -> {
            var account = session.account().get();
            var names = new VBox(0, Ui.label(account.displayName(), "user-name"), Ui.label("@" + account.username(), "user-handle"));
            var logout = Ui.iconButton(Feather.LOG_OUT, "Cerrar sesión", onLogout);
            holder.getChildren().setAll(Ui.row(10, Avatars.of(account, 36), names, Ui.spacer(), logout));
        };
        session.account().addListener((_, _, _) -> render.run());
        render.run();
        holder.getStyleClass().add("user-card");
        return holder;
    }

    @Override
    public void success(String message) {
        toast(message, Feather.CHECK_CIRCLE, Styles.SUCCESS);
    }

    @Override
    public void error(String message) {
        toast(message, Feather.ALERT_TRIANGLE, Styles.DANGER);
    }

    @Override
    public void info(String message) {
        toast(message, Feather.INFO, Styles.ACCENT);
    }

    private void toast(String message, Feather icon, String style) {
        var notification = new Notification(message, Ui.icon(icon, 18));
        notification.getStyleClass().addAll(style, Styles.ELEVATED_2);
        notification.setPrefWidth(380);
        notification.setMaxHeight(Region.USE_PREF_SIZE);
        notification.setOnClose(_ -> toasts.getChildren().remove(notification));
        toasts.getChildren().add(notification);
        var wait = new PauseTransition(Duration.seconds(style.equals(Styles.DANGER) ? 7 : 4));
        wait.setOnFinished(_ -> {
            var fade = new FadeTransition(Duration.millis(300), notification);
            fade.setToValue(0);
            fade.setOnFinished(_ -> toasts.getChildren().remove(notification));
            fade.play();
        });
        wait.play();
    }

}

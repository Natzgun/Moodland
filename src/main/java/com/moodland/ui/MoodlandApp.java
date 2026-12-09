package com.moodland.ui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import com.moodland.domain.auth.Account;
import com.moodland.ui.view.LoginView;
import com.moodland.ui.view.ShellView;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Objects;

/** JavaFX application: theme, window and switching between login and the main shell. */
public final class MoodlandApp extends Application {

    private AppContext context;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        context = AppContext.create(getHostServices());
        applyTheme(context.settings().get().darkTheme());
        scene = new Scene(new StackPane(), 1320, 840);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("app.css")).toExternalForm());
        stage.setTitle("Moodland · Gestor de modpacks para Minecraft");
        stage.getIcons().add(context.textures().block("grass_block_side", 64));
        stage.setMinWidth(1100);
        stage.setMinHeight(720);
        stage.setScene(scene);
        showLogin();
        stage.show();
    }

    private void showLogin() {
        show(new LoginView(context, this::showShell).root());
    }

    private void showShell(Account account) {
        context.settings().update(settings -> settings.withLastUsername(account.username()));
        var session = new Session(context, account);
        show(new ShellView(session, this::showLogin, this::applyTheme).root());
    }

    private void show(Parent root) {
        root.setOpacity(0);
        scene.setRoot(root);
        var fade = new FadeTransition(Duration.millis(260), root);
        fade.setToValue(1);
        fade.play();
    }

    private void applyTheme(boolean dark) {
        Application.setUserAgentStylesheet(dark ? new PrimerDark().getUserAgentStylesheet() : new PrimerLight().getUserAgentStylesheet());
    }
}

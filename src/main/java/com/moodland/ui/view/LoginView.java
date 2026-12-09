package com.moodland.ui.view;

import atlantafx.base.controls.CustomTextField;
import atlantafx.base.theme.Styles;
import com.moodland.domain.auth.Account;
import com.moodland.domain.auth.AuthService;
import com.moodland.ui.AppContext;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** Sign in / sign up screen over the Minecraft title panorama. */
public final class LoginView {

    private final AppContext context;
    private final Consumer<Account> onLogin;
    private final StackPane root = new StackPane();
    private final StackPane formHolder = new StackPane();
    private final Label error = Ui.wrapped("", "form-error");

    public LoginView(AppContext context, Consumer<Account> onLogin) {
        this.context = context;
        this.onLogin = onLogin;
        root.getStyleClass().add("login-root");
        root.getChildren().addAll(background(), overlay(), content());
    }

    public javafx.scene.Parent root() {
        return root;
    }

    private Node background() {
        var pane = new Pane();
        context.textures().panorama(0).ifPresentOrElse(image -> {
            pane.setBackground(new Background(new BackgroundImage(image, BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT,
                    BackgroundPosition.CENTER, new BackgroundSize(1, 1, true, true, false, true))));
            // Static on purpose: an endless animation under a blur repaints the whole window every
            // frame and kept a CPU core busy. Slightly enlarged so the blurred edges stay off-screen,
            // and cached so the blur is computed once instead of on every repaint.
            pane.setEffect(new GaussianBlur(6));
            pane.setScaleX(1.08);
            pane.setScaleY(1.08);
            pane.setCache(true);
        }, () -> pane.getStyleClass().add("login-fallback"));
        return pane;
    }

    private static Node overlay() {
        var overlay = new Region();
        overlay.getStyleClass().add("login-overlay");
        return overlay;
    }

    private Node content() {
        var layout = new HBox(64, brand(), card());
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(40));
        return layout;
    }

    private Node brand() {
        var textures = context.textures();
        var logo = Ui.row(16, Ui.pixel(textures.block("grass_block_side", 64), 64), Ui.label("Moodland", "brand-title"));
        var features = new VBox(14,
                feature(textures.block("crafting_table_front", 32), "Crea modpacks", "Combina mods, texturas y shaders a tu gusto."),
                feature(textures.item("redstone", 32), "Comprueba compatibilidad", "Versiones, dependencias e incompatibilidades al instante."),
                feature(textures.item("clock_00", 32), "Estima tus FPS", "Sabrás si tu equipo podrá con el modpack antes de jugar."),
                feature(textures.item("ender_eye", 32), "Juega en el launcher oficial", "Exporta y elige tu creación en Instalaciones."));
        var box = new VBox(28, logo, Ui.wrapped("Tu gestor de mods para Minecraft Java", "brand-tagline"), features);
        box.setMaxWidth(440);
        box.getStyleClass().add("login-brand");
        return box;
    }

    private static Node feature(Image icon, String title, String text) {
        var texts = new VBox(2, Ui.label(title, "feature-title"), Ui.wrapped(text, "feature-text"));
        return Ui.row(14, Ui.pixel(icon, 32), texts);
    }

    private Node card() {
        var signIn = new ToggleButton("Iniciar sesión");
        var signUp = new ToggleButton("Crear cuenta");
        signIn.getStyleClass().add(Styles.LEFT_PILL);
        signUp.getStyleClass().add(Styles.RIGHT_PILL);
        var group = new ToggleGroup();
        group.getToggles().addAll(signIn, signUp);
        signIn.setSelected(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signUp.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(signIn, javafx.scene.layout.Priority.ALWAYS);
        HBox.setHgrow(signUp, javafx.scene.layout.Priority.ALWAYS);
        group.selectedToggleProperty().addListener((_, previous, selected) -> {
            if (selected == null) {
                previous.setSelected(true);
                return;
            }
            error.setText("");
            formHolder.getChildren().setAll(selected == signIn ? loginForm() : registerForm());
        });
        formHolder.getChildren().setAll(loginForm());

        var footer = Ui.wrapped("Cuenta local de Moodland. Tu cuenta de Microsoft sigue gestionándola el launcher oficial; "
                + "Moodland nunca te la pide.", "login-footer");
        var card = new VBox(20, Ui.label("Bienvenido", "card-title"), new HBox(signIn, signUp), formHolder, error, footer);
        card.getStyleClass().add("login-card");
        card.setPrefWidth(400);
        card.setMaxWidth(400);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        return card;
    }

    private Node loginForm() {
        var username = textField(Feather.USER, "Usuario");
        username.setText(context.settings().get().lastUsername());
        var password = new PasswordField();
        password.setPromptText("Contraseña");
        var submit = primaryButton("Entrar");
        submit.setOnAction(_ -> {
            var secret = password.getText().toCharArray();
            password.clear();
            busy(submit, true);
            Async.run(() -> context.auth().login(username.getText(), secret), onLogin, message -> {
                busy(submit, false);
                error.setText(message);
            });
        });
        if (!username.getText().isBlank()) {
            javafx.application.Platform.runLater(password::requestFocus);
        }
        return new VBox(12, field("Usuario", username), field("Contraseña", password), submit);
    }

    private Node registerForm() {
        var username = textField(Feather.USER, "3 a 16 caracteres");
        var minecraftName = textField(Feather.BOX, "Opcional");
        context.minecraft().activeProfileName().ifPresent(minecraftName::setText);
        var profileStatus = Ui.label("", "profile-status");
        var avatar = new ImageView();
        avatar.setFitWidth(28);
        avatar.setFitHeight(28);
        var verify = Ui.button("Verificar", null, () -> verifyProfile(minecraftName.getText(), profileStatus, avatar), Styles.BUTTON_OUTLINED);
        var minecraftRow = Ui.row(8, minecraftName, verify);
        HBox.setHgrow(minecraftName, javafx.scene.layout.Priority.ALWAYS);

        var password = new PasswordField();
        password.setPromptText("Mínimo " + AuthService.MIN_PASSWORD_LENGTH + " caracteres");
        var confirm = new PasswordField();
        confirm.setPromptText("Repite la contraseña");
        var submit = primaryButton("Crear cuenta");
        submit.setOnAction(_ -> {
            if (!password.getText().equals(confirm.getText())) {
                error.setText("Las contraseñas no coinciden.");
                return;
            }
            var secret = password.getText().toCharArray();
            var again = password.getText().toCharArray();
            password.clear();
            confirm.clear();
            busy(submit, true);
            Async.run(() -> {
                context.auth().register(username.getText(), secret, minecraftName.getText());
                return context.auth().login(username.getText(), again);
            }, onLogin, message -> {
                busy(submit, false);
                error.setText(message);
            });
        });
        return new VBox(12, field("Usuario de Moodland", username),
                field("Nombre en Minecraft (premium)", minecraftRow, Ui.row(8, avatar, profileStatus)),
                field("Contraseña", password), field("Confirmar contraseña", confirm), submit);
    }

    private void verifyProfile(String name, Label status, ImageView avatar) {
        status.setText("Buscando…");
        Async.run(() -> context.profiles().find(name), profile -> profile.ifPresentOrElse(found -> {
            status.setText("✔ Cuenta premium: " + found.name());
            avatar.setImage(new Image("https://mc-heads.net/avatar/" + found.id() + "/28", true));
        }, () -> {
            status.setText("✖ No existe una cuenta premium con ese nombre");
            avatar.setImage(null);
        }), status::setText);
    }

    private static CustomTextField textField(Feather icon, String prompt) {
        var field = new CustomTextField();
        field.setLeft(Ui.icon(icon, 16));
        field.setPromptText(prompt);
        return field;
    }

    private static VBox field(String label, Node... nodes) {
        var box = new VBox(6, Ui.label(label, "field-label"));
        box.getChildren().addAll(nodes);
        return box;
    }

    private static Button primaryButton(String text) {
        var button = new Button(text);
        button.getStyleClass().addAll(Styles.ACCENT, "primary-wide");
        button.setDefaultButton(true);
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    private static void busy(Button button, boolean busy) {
        button.setDisable(busy);
        if (busy) {
            var spinner = new ProgressIndicator();
            spinner.setPrefSize(16, 16);
            button.setGraphic(spinner);
        } else {
            button.setGraphic(null);
        }
    }
}

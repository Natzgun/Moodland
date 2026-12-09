package com.moodland.ui.view;

import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.Styles;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Dialogs;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import com.moodland.infrastructure.launcher.MinecraftDirectory;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.util.function.Consumer;

/** Minecraft folder, library, cache, appearance and account. */
final class SettingsView implements View {

    private final Session session;
    private final Runnable onLogout;
    private final Consumer<Boolean> applyTheme;
    private final ScrollPane root = new ScrollPane();
    private final TextField minecraftPath = new TextField();
    private final Label minecraftStatus = new Label();
    private final Label cacheStats = new Label();

    SettingsView(Session session, Runnable onLogout, Consumer<Boolean> applyTheme) {
        this.session = session;
        this.onLogout = onLogout;
        this.applyTheme = applyTheme;
        var page = new VBox(18, new VBox(4, Ui.title("Ajustes"), Ui.subtitle("Configura dónde está Minecraft y cómo se ve Moodland.")),
                minecraftCard(), libraryCard(), cacheCard(), appearanceCard(), accountCard(), aboutCard());
        page.getStyleClass().add("page");
        page.setMaxWidth(900);
        root.setContent(page);
        root.setFitToWidth(true);
        root.getStyleClass().add("page-scroll");
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        minecraftPath.setText(session.context().minecraft().directory().toString());
        refreshMinecraftStatus();
        refreshCacheStats();
    }

    private Node minecraftCard() {
        HBox.setHgrow(minecraftPath, Priority.ALWAYS);
        var browse = Ui.button("Cambiar…", Feather.FOLDER, () -> {
            var chooser = new DirectoryChooser();
            chooser.setTitle("Carpeta .minecraft");
            var current = new File(minecraftPath.getText());
            if (current.isDirectory()) {
                chooser.setInitialDirectory(current);
            }
            var chosen = chooser.showDialog(root.getScene().getWindow());
            if (chosen != null) {
                saveMinecraftPath(chosen.getAbsolutePath());
            }
        }, Styles.BUTTON_OUTLINED);
        var detect = Ui.button("Detectar", Feather.CROSSHAIR, () -> saveMinecraftPath(""), Styles.FLAT);
        minecraftPath.setOnAction(_ -> saveMinecraftPath(minecraftPath.getText()));
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().block("grass_block_side", 32), 24), Ui.sectionTitle("Minecraft")),
                Ui.wrapped("Carpeta del launcher oficial. Al exportar, Moodland crea las instalaciones en moodland/instances dentro de ella "
                        + "y añade un perfil a launcher_profiles.json (con copia de seguridad).", Styles.TEXT_MUTED),
                Ui.row(8, minecraftPath, browse, detect), minecraftStatus);
    }

    private void saveMinecraftPath(String path) {
        session.context().settings().update(settings -> settings.withMinecraftDirectory(path.strip()));
        minecraftPath.setText(path.isBlank() ? MinecraftDirectory.defaultLocation().toString() : path.strip());
        refreshMinecraftStatus();
        session.notifier().success("Ruta de Minecraft actualizada");
    }

    private void refreshMinecraftStatus() {
        var minecraft = session.context().minecraft();
        if (minecraft.exists()) {
            minecraftStatus.setText("✔ Encontrado · " + Formats.plural(minecraft.installedVersions().size(), "versión instalada", "versiones instaladas")
                    + minecraft.activeProfileName().map(name -> " · cuenta del launcher: " + name).orElse(""));
            minecraftStatus.getStyleClass().setAll("label", Styles.SUCCESS);
        } else {
            minecraftStatus.setText("✖ No existe esa carpeta. Abre el launcher oficial una vez o elige la ruta correcta.");
            minecraftStatus.getStyleClass().setAll("label", Styles.DANGER);
        }
    }

    private Node libraryCard() {
        var library = session.context().paths().library().toString();
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().block("bookshelf", 32), 24), Ui.sectionTitle("Biblioteca")),
                Ui.wrapped("Tus archivos se guardan aquí, separados de .minecraft, para que puedas armar varios modpacks distintos.", Styles.TEXT_MUTED),
                Ui.row(10, Ui.label(library, "mono"), Ui.spacer(),
                        Ui.button("Abrir", Feather.FOLDER, () -> session.context().open(library), Styles.BUTTON_OUTLINED)));
    }

    private Node cacheCard() {
        var clear = Ui.button("Vaciar caché", Feather.TRASH, () -> {
            if (Dialogs.confirm(root, "Vaciar caché", "Se borrará la información guardada de Modrinth, Mojang y de los archivos analizados. "
                    + "Se volverá a descargar cuando haga falta.", "Vaciar")) {
                session.context().cache().clear();
                refreshCacheStats();
                session.reloadLibrary(true);
                session.notifier().success("Caché vaciada");
            }
        }, Styles.BUTTON_OUTLINED, Styles.DANGER);
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().block("obsidian", 32), 24), Ui.sectionTitle("Caché")),
                Ui.wrapped("Moodland guarda las respuestas de las APIs (versiones de Minecraft, datos de Modrinth, perfiles) y los metadatos "
                        + "de cada archivo, así funciona rápido y también sin conexión.", Styles.TEXT_MUTED),
                Ui.row(10, cacheStats, Ui.spacer(), clear));
    }

    private void refreshCacheStats() {
        Async.run(() -> session.context().cache().stats(), stats -> cacheStats.setText(
                Formats.plural(stats.entries(), "entrada", "entradas") + " · " + Formats.bytes(stats.bytes())), cacheStats::setText);
    }

    private Node appearanceCard() {
        var dark = new ToggleSwitch("Tema oscuro");
        dark.setSelected(session.context().settings().get().darkTheme());
        dark.selectedProperty().addListener((_, _, value) -> {
            session.context().settings().update(settings -> settings.withDarkTheme(value));
            applyTheme.accept(value);
        });
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().item("painting", 32), 24), Ui.sectionTitle("Apariencia")), dark);
    }

    private Node accountCard() {
        var account = session.account().get();
        var minecraftName = new TextField(account.minecraftName());
        minecraftName.setPromptText("Nombre premium de Minecraft");
        var status = Ui.label("", Styles.TEXT_MUTED);
        var save = Ui.button("Verificar y guardar", Feather.CHECK, () -> {
            var name = minecraftName.getText().strip();
            Async.run(() -> name.isEmpty() ? java.util.Optional.<com.moodland.domain.port.ProfileLookup.MinecraftProfile>empty()
                    : session.context().profiles().find(name), profile -> {
                if (!name.isEmpty() && profile.isEmpty()) {
                    status.setText("✖ No existe una cuenta premium con ese nombre");
                    return;
                }
                var updated = session.context().auth().updateMinecraftName(session.account().get(),
                        profile.map(com.moodland.domain.port.ProfileLookup.MinecraftProfile::name).orElse(""));
                session.account().set(updated);
                status.setText("✔ Guardado");
            }, status::setText);
        }, Styles.BUTTON_OUTLINED);
        HBox.setHgrow(minecraftName, Priority.ALWAYS);
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().item("writable_book", 32), 24), Ui.sectionTitle("Cuenta")),
                Ui.label("Usuario de Moodland: " + account.username(), Styles.TEXT_BOLD),
                Ui.wrapped("Tu nombre de Minecraft se usa para mostrar tu cabeza de jugador. Se comprueba con la API pública de Mojang.", Styles.TEXT_MUTED),
                Ui.row(8, minecraftName, save), status,
                Ui.button("Cerrar sesión", Feather.LOG_OUT, onLogout, Styles.FLAT, Styles.DANGER));
    }

    private Node aboutCard() {
        return Ui.card(Ui.row(10, Ui.pixel(session.context().textures().item("book", 32), 24), Ui.sectionTitle("Acerca de")),
                Ui.label("Moodland 1.0.0 · Java " + Runtime.version().feature() + " · JavaFX " + System.getProperty("javafx.runtime.version"), Styles.TEXT_MUTED),
                Ui.wrapped("Datos: Modrinth API v2, Mojang piston-meta y API de perfiles, Fabric Meta, Quilt Meta y mc-heads.net. "
                        + "Las imágenes de Minecraft se leen de tu propia instalación del juego. Moodland no está afiliado a Mojang ni a Microsoft.",
                        Styles.TEXT_MUTED, Styles.TEXT_SMALL),
                Ui.label("Datos de la app: " + session.context().paths().home(), "mono"));
    }
}

package com.moodland.ui.view;

import atlantafx.base.controls.CustomTextField;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.GameTarget;
import com.moodland.domain.model.Loader;
import com.moodland.domain.port.ProjectCatalog;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

/** Search Modrinth for content compatible with a chosen game version and install it. */
final class ExploreView implements View {

    private final Session session;
    private final VBox root = new VBox(18);
    private final CustomTextField query = new CustomTextField();
    private final ToggleGroup typeGroup = new ToggleGroup();
    private final ComboBox<String> version = new ComboBox<>();
    private final ComboBox<Loader> loader = new ComboBox<>(FXCollections.observableArrayList(Loader.FABRIC, Loader.QUILT, Loader.FORGE, Loader.NEOFORGE));
    private final VBox results = new VBox(10);
    private final Button more = Ui.button("Cargar más", Feather.CHEVRONS_DOWN, () -> search(false), Styles.FLAT);
    private int offset;

    ExploreView(Session session) {
        this.session = session;
        query.setPromptText("Buscar en Modrinth: sodium, faithful, complementary…");
        query.setLeft(Ui.icon(Feather.SEARCH, 16));
        query.setOnAction(_ -> search(true));
        HBox.setHgrow(query, Priority.ALWAYS);
        var types = new HBox(type("Mods", ContentType.MOD, Styles.LEFT_PILL), type("Texturas", ContentType.RESOURCE_PACK, Styles.CENTER_PILL),
                type("Shaders", ContentType.SHADER, Styles.RIGHT_PILL));
        typeGroup.getToggles().getFirst().setSelected(true);
        typeGroup.selectedToggleProperty().addListener((_, previous, selected) -> {
            if (selected == null) {
                previous.setSelected(true);
            } else {
                search(true);
            }
        });
        loader.setValue(Loader.FABRIC);
        loader.valueProperty().addListener((_, _, _) -> search(true));
        version.valueProperty().addListener((_, _, _) -> search(true));

        var bar = Ui.row(10, query, types, Ui.label("Para", Styles.TEXT_MUTED), version, loader,
                Ui.button("Buscar", Feather.SEARCH, () -> search(true), Styles.ACCENT));
        var scroll = new ScrollPane(new VBox(12, results, more));
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add(Tweaks.EDGE_TO_EDGE);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        more.setVisible(false);
        root.getChildren().addAll(new VBox(4, Ui.title("Explorar"),
                Ui.subtitle("Descubre contenido en Modrinth. Solo se muestran resultados publicados para la versión elegida; "
                        + "al instalar se descargan también sus dependencias obligatorias.")), bar, scroll);
        root.getStyleClass().add("page");

        Async.run(() -> session.context().versions().releases(), releases -> {
            version.getItems().setAll(releases);
            var installed = session.context().minecraft().installedVersions();
            version.setValue(releases.stream().filter(installed::contains).findFirst().orElse(releases.stream().findFirst().orElse(null)));
        }, session.notifier()::error);
    }

    @Override
    public Node root() {
        return root;
    }

    private ToggleButton type(String text, ContentType type, String style) {
        var toggle = new ToggleButton(text);
        toggle.setUserData(type);
        toggle.getStyleClass().add(style);
        toggle.setToggleGroup(typeGroup);
        return toggle;
    }

    private ContentType selectedType() {
        return (ContentType) typeGroup.getSelectedToggle().getUserData();
    }

    private GameTarget target() {
        return new GameTarget(version.getValue(), loader.getValue(), "", 0);
    }

    private void search(boolean reset) {
        if (version.getValue() == null || typeGroup.getSelectedToggle() == null) {
            return;
        }
        loader.setDisable(selectedType() != ContentType.MOD);
        if (reset) {
            offset = 0;
            results.getChildren().setAll(centered(new ProgressIndicator()));
        }
        var type = selectedType();
        var target = target();
        Async.run(() -> session.context().catalog().search(query.getText(), type, target, offset), entries -> {
            if (reset) {
                results.getChildren().clear();
            } else {
                results.getChildren().removeIf(node -> node instanceof HBox box && box.getChildren().getFirst() instanceof ProgressIndicator);
            }
            entries.forEach(entry -> results.getChildren().add(card(entry, type, target)));
            if (results.getChildren().isEmpty()) {
                results.getChildren().add(Ui.emptyState(session.context().textures().item("compass_00", 32), "Sin resultados",
                        "Prueba con otro nombre o con otra versión de Minecraft."));
            }
            offset += entries.size();
            more.setVisible(entries.size() == 20);
        }, message -> {
            results.getChildren().setAll(Ui.emptyState(session.context().textures().item("barrier", 32), "No se pudo buscar", message));
            more.setVisible(false);
        });
    }

    private Node card(ProjectCatalog.Entry entry, ContentType type, GameTarget target) {
        var icon = new ImageView(entry.iconUrl().isBlank() ? ContentIcons.typeTexture(session.context(), type, 32)
                : new Image(entry.iconUrl(), 112, 112, true, true, true));
        icon.setFitWidth(56);
        icon.setFitHeight(56);
        icon.setPreserveRatio(true);
        Ui.rounded(icon, 10);
        var categories = new HBox(6);
        entry.categories().stream().limit(4).forEach(category -> categories.getChildren().add(Ui.badge(category, "muted")));
        var texts = new VBox(4, Ui.row(8, Ui.label(entry.title(), "item-title"), Ui.label("por " + entry.author(), Styles.TEXT_MUTED)),
                Ui.wrapped(entry.description(), Styles.TEXT_SMALL),
                Ui.row(10, Ui.icon(Feather.DOWNLOAD, 12), Ui.label(Formats.count(entry.downloads()) + " descargas", Styles.TEXT_MUTED, Styles.TEXT_SMALL), categories));
        HBox.setHgrow(texts, Priority.ALWAYS);
        var install = new Button();
        styleInstall(install, session.context().catalog().isInLibrary(entry.projectId()));
        install.setOnAction(_ -> install(entry, type, target, install));
        var open = Ui.iconButton(Feather.EXTERNAL_LINK, "Ver en Modrinth",
                () -> session.context().open("https://modrinth.com/" + type.modrinthType() + "/" + entry.slug()));
        var row = Ui.row(16, icon, texts, open, install);
        row.getStyleClass().add("result-card");
        return row;
    }

    private void styleInstall(Button button, boolean installed) {
        button.getStyleClass().removeAll(Styles.ACCENT, Styles.SUCCESS);
        button.setText(installed ? "En tu biblioteca" : "Instalar");
        button.setGraphic(Ui.icon(installed ? Feather.CHECK : Feather.DOWNLOAD_CLOUD, 16));
        button.getStyleClass().add(installed ? Styles.SUCCESS : Styles.ACCENT);
        button.setDisable(installed);
    }

    private void install(ProjectCatalog.Entry entry, ContentType type, GameTarget target, Button button) {
        button.setDisable(true);
        button.setText("Descargando…");
        Async.run(() -> session.context().catalog().install(entry.projectId(), type, target), report -> {
            styleInstall(button, true);
            if (report.installed().isEmpty()) {
                session.notifier().error("No hay una versión de «" + entry.title() + "» para " + target.minecraftVersion());
                styleInstall(button, false);
            } else {
                session.notifier().success("Instalado: " + String.join(", ", report.installed()));
            }
            session.reloadLibrary(false);
        }, message -> {
            styleInstall(button, false);
            session.notifier().error(message);
        });
    }

    private static HBox centered(Node node) {
        var box = new HBox(node);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(40));
        return box;
    }
}

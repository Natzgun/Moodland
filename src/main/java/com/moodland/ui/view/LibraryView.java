package com.moodland.ui.view;

import atlantafx.base.controls.CustomTextField;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Dependency;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.OnlineInfo;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Dialogs;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Everything the user owns, with metadata read from the files and from Modrinth. */
final class LibraryView implements View {

    private final Session session;
    private final VBox root = new VBox(18);
    private final FilteredList<ContentItem> filtered;
    private final ListView<ContentItem> list;
    private final ScrollPane details = new ScrollPane();
    private final CustomTextField search = new CustomTextField();
    private final ToggleGroup typeFilter = new ToggleGroup();

    LibraryView(Session session) {
        this.session = session;
        filtered = new FilteredList<>(session.library(), _ -> true);
        list = new ListView<>(filtered);
        list.setCellFactory(_ -> new ItemCell());
        list.getStyleClass().addAll(Tweaks.EDGE_TO_EDGE, "content-list");
        list.setPlaceholder(Ui.emptyState(session.context().textures().block("bookshelf", 32), "Tu biblioteca está vacía",
                "Importa tus mods, texturas y shaders desde .minecraft, arrastra archivos aquí o descárgalos desde Explorar.",
                Ui.button("Importar desde .minecraft", Feather.DOWNLOAD, this::importFromMinecraft, Styles.ACCENT)));
        list.getSelectionModel().selectedItemProperty().addListener((_, _, item) -> showDetails(item));
        details.setFitToWidth(true);
        details.getStyleClass().add("details-pane");
        showDetails(null);

        var split = new SplitPane(list, details);
        split.setDividerPositions(0.56);
        VBox.setVgrow(split, Priority.ALWAYS);
        root.getChildren().addAll(header(), toolbar(), split);
        root.getStyleClass().add("page");
        enableDragAndDrop();
        session.library().addListener((javafx.collections.ListChangeListener<? super ContentItem>) _ -> showDetails(list.getSelectionModel().getSelectedItem()));
    }

    @Override
    public Node root() {
        return root;
    }

    private Node header() {
        return new VBox(4, Ui.title("Biblioteca"),
                Ui.subtitle("Tus mods, packs de texturas y shaders. Moodland lee sus metadatos y los consulta en Modrinth."));
    }

    private Node toolbar() {
        search.setPromptText("Buscar por nombre, id o autor…");
        search.setLeft(Ui.icon(Feather.SEARCH, 16));
        search.setPrefWidth(320);
        search.textProperty().addListener((_, _, _) -> applyFilter());

        var filters = new HBox();
        addFilter(filters, "Todos", null, Styles.LEFT_PILL);
        addFilter(filters, "Mods", ContentType.MOD, Styles.CENTER_PILL);
        addFilter(filters, "Texturas", ContentType.RESOURCE_PACK, Styles.CENTER_PILL);
        addFilter(filters, "Shaders", ContentType.SHADER, Styles.RIGHT_PILL);
        typeFilter.getToggles().getFirst().setSelected(true);
        typeFilter.selectedToggleProperty().addListener((_, previous, selected) -> {
            if (selected == null) {
                previous.setSelected(true);
            }
            applyFilter();
        });

        return Ui.row(10, search, filters, Ui.spacer(),
                Ui.button("Importar archivos", Feather.UPLOAD, this::chooseFiles, Styles.BUTTON_OUTLINED),
                Ui.button("Desde .minecraft", Feather.DOWNLOAD, this::importFromMinecraft, Styles.BUTTON_OUTLINED),
                Ui.iconButton(Feather.REFRESH_CW, "Volver a analizar y consultar Modrinth", () -> session.reloadLibrary(true)),
                Ui.iconButton(Feather.FOLDER, "Abrir carpeta de la biblioteca", () -> session.context().open(session.context().paths().library().toString())));
    }

    private void addFilter(HBox box, String text, ContentType type, String style) {
        var toggle = new ToggleButton(text);
        toggle.setUserData(type);
        toggle.getStyleClass().add(style);
        toggle.setToggleGroup(typeFilter);
        box.getChildren().add(toggle);
    }

    private void applyFilter() {
        var query = search.getText().strip().toLowerCase(Locale.ROOT);
        var type = typeFilter.getSelectedToggle() == null ? null : (ContentType) typeFilter.getSelectedToggle().getUserData();
        filtered.setPredicate(item -> (type == null || item.type() == type) && (query.isEmpty()
                || (item.displayName() + " " + item.id() + " " + String.join(" ", item.authors()) + " " + item.fileName())
                .toLowerCase(Locale.ROOT).contains(query)));
    }

    private void chooseFiles() {
        var chooser = new FileChooser();
        chooser.setTitle("Importar mods, texturas o shaders");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mods y packs (*.jar, *.zip)", "*.jar", "*.zip"));
        var files = chooser.showOpenMultipleDialog(root.getScene().getWindow());
        if (files != null) {
            importFiles(files.stream().map(File::toPath).toList());
        }
    }

    private void enableDragAndDrop() {
        root.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        root.setOnDragDropped(event -> {
            var files = event.getDragboard().getFiles();
            importFiles(files.stream().map(File::toPath).toList());
            event.setDropCompleted(true);
            event.consume();
        });
    }

    private void importFiles(List<Path> files) {
        Async.run(() -> session.context().library().importFiles(files), report -> {
            if (!report.imported().isEmpty()) {
                session.notifier().success("Importado: " + String.join(", ", report.imported()));
            }
            report.skipped().forEach(skipped -> session.notifier().error("Omitido: " + skipped));
            session.reloadLibrary(true);
        }, session.notifier()::error);
    }

    private void importFromMinecraft() {
        session.notifier().info("Importando desde " + session.context().minecraft().directory() + "…");
        Async.run(() -> session.context().library().importFromMinecraft(), report -> {
            session.notifier().success("Importados " + Formats.plural(report.imported().size(), "elemento", "elementos"));
            session.reloadLibrary(true);
        }, session.notifier()::error);
    }

    private void showDetails(ContentItem item) {
        if (item == null) {
            var empty = Ui.emptyState(session.context().textures().item("book", 32), "Selecciona un elemento",
                    "Verás su versión, para qué Minecraft fue diseñado, sus dependencias e incompatibilidades.");
            details.setContent(empty);
            return;
        }
        var context = session.context();
        var header = Ui.row(16, ContentIcons.view(context, item, 72), new VBox(6,
                Ui.wrapped(item.displayName(), Styles.TITLE_3),
                Ui.row(6, Ui.badge(item.type().displayName(), "accent"),
                        item.version().isBlank() ? new HBox() : Ui.badge("v" + item.version(), "muted"),
                        item.type() == ContentType.MOD && item.loader() != Loader.UNKNOWN ? Ui.badge(item.loader().displayName(), "muted") : new HBox(),
                        item.clientOnly() ? Ui.badge("Solo cliente", "muted") : new HBox())));
        var body = new VBox(18, header);
        if (!item.bestDescription().isBlank()) {
            body.getChildren().add(Ui.wrapped(item.bestDescription(), "description"));
        }
        if (!item.authors().isEmpty()) {
            body.getChildren().add(spec("Autores", String.join(", ", item.authors())));
        }
        body.getChildren().addAll(spec("Archivo", item.fileName()), spec("Tamaño", Formats.bytes(item.sizeBytes())));
        item.packFormatRange().ifPresent(range -> body.getChildren().add(spec("Formato de pack", range.toString())));
        item.onlineInfo().ifPresentOrElse(info -> body.getChildren().add(onlineSection(item, info)),
                () -> body.getChildren().add(Ui.wrapped("Este archivo no está publicado en Modrinth (o no hay conexión). "
                        + "La compatibilidad se evalúa con sus metadatos locales.", Styles.TEXT_MUTED)));
        if (!item.dependencies().isEmpty()) {
            body.getChildren().add(relations("Requiere", item.dependencies(), true));
        }
        if (!item.breaks().isEmpty()) {
            body.getChildren().add(relations("Incompatible con", item.breaks(), false));
        }
        var delete = Ui.button("Eliminar", Feather.TRASH_2, () -> delete(item), Styles.DANGER, Styles.BUTTON_OUTLINED);
        var open = Ui.button("Abrir carpeta", Feather.FOLDER, () -> context.open(context.library().directory(item.type()).toString()), Styles.BUTTON_OUTLINED);
        body.getChildren().add(Ui.row(10, open, delete));
        body.setPadding(new Insets(20));
        details.setContent(body);
    }

    private Node onlineSection(ContentItem item, OnlineInfo info) {
        var versions = new FlowPane(6, 6);
        var shown = info.gameVersions().size() > 12 ? info.gameVersions().subList(info.gameVersions().size() - 12, info.gameVersions().size()) : info.gameVersions();
        shown.forEach(version -> versions.getChildren().add(Ui.badge(version, "muted")));
        var box = new VBox(10, Ui.row(8, Ui.icon(Feather.GLOBE, 16), Ui.label("Modrinth · " + info.title(), "section-title"), Ui.spacer(),
                Ui.button("Ver página", Feather.EXTERNAL_LINK, () -> session.context().open(info.pageUrl(item.type())), Styles.FLAT)),
                Ui.label("Publicado para Minecraft:", Styles.TEXT_MUTED), versions);
        if (!info.loaders().isEmpty()) {
            box.getChildren().add(spec("Loaders", String.join(", ", info.loaders())));
        }
        if (!info.categories().isEmpty()) {
            box.getChildren().add(spec("Categorías", String.join(", ", info.categories())));
        }
        box.getStyleClass().add("inset-box");
        return box;
    }

    private Node relations(String title, List<Dependency> relations, boolean required) {
        var box = new VBox(6, Ui.label(title, "section-title"));
        for (var relation : relations) {
            var present = session.library().stream().filter(item -> item.type() == ContentType.MOD)
                    .anyMatch(item -> item.allProvided().anyMatch(provided -> provided.id().equals(relation.modId())));
            var platform = com.moodland.domain.compatibility.CompatibilityContext.PLATFORM_IDS.contains(relation.modId());
            var icon = platform ? Feather.CPU : (present == required ? Feather.CHECK : Feather.X);
            var style = platform ? "muted-icon" : (present == required ? "ok-icon" : "bad-icon");
            var glyph = Ui.icon(icon, 14);
            glyph.getStyleClass().add(style);
            box.getChildren().add(Ui.row(8, glyph, Ui.label(relation.modId(), Styles.TEXT_BOLD), Ui.label(relation.describeRange(), Styles.TEXT_MUTED)));
        }
        return box;
    }

    private static Node spec(String name, String value) {
        var label = Ui.label(name, "spec-name");
        label.setMinWidth(120);
        var row = new HBox(12, label, Ui.wrapped(value, "spec-value"));
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }

    private void delete(ContentItem item) {
        if (Dialogs.confirm(root, "Eliminar " + item.displayName(), "Se borrará " + item.fileName()
                + " de tu biblioteca de Moodland (no de .minecraft).", "Eliminar")) {
            Async.run(() -> {
                session.context().library().delete(item);
                return true;
            }, _ -> {
                session.library().remove(item);
                session.notifier().success("Eliminado " + item.displayName());
            }, session.notifier()::error);
        }
    }

    private final class ItemCell extends ListCell<ContentItem> {
        ItemCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(ContentItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            var subtitle = item.version().isBlank() ? item.fileName() : "v" + item.version();
            if (item.type() == ContentType.MOD && item.loader() != Loader.UNKNOWN) {
                subtitle += " · " + item.loader().displayName();
            }
            var mcVersions = item.onlineInfo().map(OnlineInfo::gameVersions).filter(v -> !v.isEmpty())
                    .map(v -> " · MC " + (v.size() == 1 ? v.getFirst() : v.getFirst() + " – " + v.getLast())).orElse("");
            var texts = new VBox(2, Ui.label(item.displayName(), "item-title"), Ui.label(subtitle + mcVersions, Styles.TEXT_MUTED));
            HBox.setHgrow(texts, Priority.ALWAYS);
            var online = item.onlineInfo().isPresent() ? Ui.badge("Modrinth", "success") : Ui.badge("Local", "muted");
            var row = Ui.row(14, ContentIcons.view(session.context(), item, 40), texts, Ui.badge(item.type().displayName(), "accent"), online);
            row.setPadding(new Insets(6, 8, 6, 8));
            setGraphic(row);
            setText(null);
        }
    }
}

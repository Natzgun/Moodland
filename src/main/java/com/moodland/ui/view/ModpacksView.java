package com.moodland.ui.view;

import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Ui;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

/** List of the user's modpacks plus the editor of the selected one. */
final class ModpacksView implements View {

    private final Session session;
    private final BorderPane root = new BorderPane();
    private final ListView<Modpack> list;
    private final StackPane editorHolder = new StackPane();

    ModpacksView(Session session) {
        this.session = session;
        list = new ListView<>(session.modpacks());
        list.setCellFactory(_ -> new ModpackCell());
        list.getStyleClass().addAll(Tweaks.EDGE_TO_EDGE, "content-list");
        list.setPlaceholder(Ui.label("Sin modpacks todavía", Styles.TEXT_MUTED));
        list.getSelectionModel().selectedItemProperty().addListener((_, previous, selected) -> {
            if (selected != null && (previous == null || !previous.id().equals(selected.id()))) {
                open(selected);
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);

        var create = Ui.button("Nuevo modpack", Feather.PLUS, this::create, Styles.ACCENT);
        create.setMaxWidth(Double.MAX_VALUE);
        var left = new VBox(14, Ui.title("Modpacks"), Ui.subtitle("Combina contenido de tu biblioteca y expórtalo al launcher."), create, list);
        left.setPrefWidth(280);
        left.setMinWidth(250);
        left.setPadding(new Insets(24, 16, 24, 28));

        root.setLeft(left);
        root.setCenter(editorHolder);
        editorHolder.setPadding(new Insets(24, 24, 0, 8));
        showEmpty();
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        if (list.getSelectionModel().isEmpty() && !session.modpacks().isEmpty()) {
            list.getSelectionModel().selectFirst();
        }
    }

    private void showEmpty() {
        editorHolder.getChildren().setAll(Ui.emptyState(session.context().textures().block("crafting_table_front", 32),
                "Crea tu primer modpack",
                "Elige una versión de Minecraft, marca los mods, texturas y shader que quieras, y Moodland te dirá si son compatibles y cuántos FPS esperar.",
                Ui.button("Nuevo modpack", Feather.PLUS, this::create, Styles.ACCENT)));
    }

    private void create() {
        Async.run(() -> {
            var installed = session.context().minecraft().installedVersions();
            var releases = session.context().versions().releases();
            var version = releases.stream().filter(installed::contains).findFirst()
                    .or(() -> releases.stream().findFirst()).orElse("1.21.1");
            var loaders = session.context().versions().loaderVersions(Loader.FABRIC, version);
            var number = session.modpacks().size() + 1;
            var draft = session.modpackService().create("Mi modpack " + number, version, Loader.FABRIC);
            return session.modpackService().save(new Modpack(draft.id(), draft.name(), "", version, Loader.FABRIC,
                    loaders.stream().findFirst().orElse(""), draft.mods(), draft.resourcePacks(), "", draft.memoryMb(),
                    draft.renderDistance(), draft.icon(), draft.createdAt(), draft.updatedAt()));
        }, created -> {
            session.reloadModpacks();
            select(created);
        }, session.notifier()::error);
    }

    private void open(Modpack modpack) {
        var editor = new ModpackEditor(session, modpack, this::saved, _ -> {
            session.reloadModpacks();
            session.notifier().success("Modpack eliminado");
            if (session.modpacks().isEmpty()) {
                showEmpty();
            } else {
                list.getSelectionModel().selectFirst();
            }
        });
        editorHolder.getChildren().setAll(editor.root());
    }

    private void saved(Modpack modpack) {
        session.reloadModpacks();
        select(modpack);
    }

    private void select(Modpack modpack) {
        session.modpacks().stream().filter(m -> m.id().equals(modpack.id())).findFirst().ifPresent(found -> {
            var current = list.getSelectionModel().getSelectedItem();
            if (current == null || !current.id().equals(found.id())) {
                list.getSelectionModel().select(found);
            } else {
                list.refresh();
            }
        });
    }

    private final class ModpackCell extends ListCell<Modpack> {
        ModpackCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Modpack modpack, boolean empty) {
            super.updateItem(modpack, empty);
            setText(null);
            if (empty || modpack == null) {
                setGraphic(null);
                return;
            }
            var texts = new VBox(2, Ui.label(modpack.name(), "item-title"), Ui.label(HomeView.describe(modpack), Styles.TEXT_MUTED, Styles.TEXT_SMALL));
            var row = Ui.row(12, Ui.pixel(ContentIcons.launcherIcon(session.context(), modpack.icon(), 32), 34), texts);
            row.setPadding(new Insets(6, 4, 6, 4));
            setGraphic(row);
        }
    }
}

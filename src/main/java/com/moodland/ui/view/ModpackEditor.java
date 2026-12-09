package com.moodland.ui.view;

import atlantafx.base.controls.CustomTextField;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import com.moodland.application.ModpackEvaluation;
import com.moodland.domain.compatibility.VersionPredicate;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Dependency;
import com.moodland.domain.model.Issue;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.model.OnlineInfo;
import com.moodland.domain.model.Severity;
import com.moodland.domain.performance.FpsEstimate;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Dialogs;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/** Edits one modpack and evaluates compatibility and performance as the user changes it. */
final class ModpackEditor {

    private enum Fit { COMPATIBLE, INCOMPATIBLE, UNKNOWN }

    private static final double WIDE_LAYOUT = 860;

    private final Session session;
    private final Consumer<Modpack> onSaved;
    private final Consumer<Modpack> onDeleted;
    private Modpack modpack;

    private final BorderPane root = new BorderPane();
    private final TextField name = new TextField();
    private final TextField description = new TextField();
    private final ComboBox<String> icon = new ComboBox<>();
    private final ComboBox<String> minecraftVersion = new ComboBox<>();
    private final ComboBox<Loader> loader = new ComboBox<>(FXCollections.observableArrayList(Loader.selectable()));
    private final ComboBox<String> loaderVersion = new ComboBox<>();
    private final Label loaderHint = Ui.wrapped("", Styles.TEXT_MUTED, Styles.TEXT_SMALL);
    private final Slider memory = new Slider();
    private final Slider renderDistance = new Slider(2, 32, 12);
    private final Label memoryLabel = new Label();
    private final Label distanceLabel = new Label();

    private final LinkedHashSet<String> selectedMods = new LinkedHashSet<>();
    private final ObservableList<String> packOrder = FXCollections.observableArrayList();
    private String shader = "";

    private final FilteredList<ContentItem> modItems;
    private final ListView<ContentItem> modList;
    private final ListView<ContentItem> packList = new ListView<>();
    private final ListView<String> packOrderList = new ListView<>(packOrder);
    private final ListView<String> shaderList = new ListView<>();
    private final CustomTextField modSearch = new CustomTextField();
    private final CheckBox onlyCompatible = new CheckBox("Solo compatibles");
    private final Tab modsTab = new Tab();
    private final Tab packsTab = new Tab();
    private final Tab shaderTab = new Tab();

    private final VBox issuesBox = new VBox(8);
    private final VBox performanceBox = new VBox(10);
    private final PauseTransition debounce = new PauseTransition(Duration.millis(180));
    private ModpackEvaluation evaluation;
    private boolean loading = true;

    ModpackEditor(Session session, Modpack modpack, Consumer<Modpack> onSaved, Consumer<Modpack> onDeleted) {
        this.session = session;
        this.modpack = modpack;
        this.onSaved = onSaved;
        this.onDeleted = onDeleted;
        modItems = new FilteredList<>(session.library().filtered(item -> item.type() == ContentType.MOD));
        modList = new ListView<>(modItems);
        debounce.setOnFinished(_ -> evaluate());

        var form = new VBox(16, generalCard(), gameCard(), contentCard());
        form.setPadding(new Insets(4, 8, 24, 4));
        var formScroll = new ScrollPane(form);
        formScroll.setFitToWidth(true);
        formScroll.getStyleClass().add(Tweaks.EDGE_TO_EDGE);

        var side = new VBox(16, Ui.card(Ui.row(8, Ui.icon(Feather.SHIELD, 18), Ui.sectionTitle("Compatibilidad")), issuesBox),
                Ui.card(Ui.row(8, Ui.icon(Feather.ACTIVITY, 18), Ui.sectionTitle("Rendimiento estimado")), performanceBox));
        side.setPadding(new Insets(4, 4, 24, 12));
        side.setMinWidth(0);
        var sideScroll = new ScrollPane(side);
        sideScroll.setFitToWidth(true);
        sideScroll.setPrefWidth(370);
        sideScroll.setMinWidth(340);
        sideScroll.getStyleClass().add(Tweaks.EDGE_TO_EDGE);

        root.setCenter(formScroll);
        root.setRight(sideScroll);
        root.setBottom(actions());
        // Responsive: with little room the evaluation panel moves below the form.
        root.widthProperty().addListener((_, _, width) -> {
            var wide = width.doubleValue() >= WIDE_LAYOUT;
            if (wide && root.getRight() == null) {
                form.getChildren().remove(side);
                sideScroll.setContent(side);
                root.setRight(sideScroll);
            } else if (!wide && root.getRight() != null) {
                root.setRight(null);
                sideScroll.setContent(null);
                form.getChildren().add(1, side);
            }
        });
        load(modpack);
        session.library().addListener((javafx.collections.ListChangeListener<? super ContentItem>) _ -> refreshLists());
        session.hardware().addListener((_, _, _) -> changed());
    }

    Node root() {
        return root;
    }

    // ---------------------------------------------------------------- form

    private Node generalCard() {
        icon.getItems().setAll(ContentIcons.LAUNCHER_ICONS);
        icon.setCellFactory(_ -> new IconCell());
        icon.setButtonCell(new IconCell());
        icon.setPrefWidth(190);
        name.setPromptText("Nombre del modpack");
        name.getStyleClass().add("name-field");
        description.setPromptText("Descripción (opcional)");
        HBox.setHgrow(name, Priority.ALWAYS);
        name.textProperty().addListener((_, _, _) -> changed());
        icon.valueProperty().addListener((_, _, _) -> changed());
        return Ui.card(Ui.row(12, icon, name), description);
    }

    private Node gameCard() {
        loader.valueProperty().addListener((_, _, _) -> {
            loadLoaderVersions();
            refreshLists();
            changed();
        });
        minecraftVersion.valueProperty().addListener((_, _, _) -> {
            loadLoaderVersions();
            refreshLists();
            changed();
        });
        loaderVersion.valueProperty().addListener((_, _, _) -> changed());
        minecraftVersion.setPrefWidth(170);
        loader.setPrefWidth(170);
        loaderVersion.setPrefWidth(200);

        var hardware = session.hardware().get();
        var maxMemory = hardware == null ? 16_384 : (int) Math.min(16_384, Math.max(2048, hardware.totalMemoryMb() * 3 / 4 / 512 * 512));
        memory.setMin(1024);
        memory.setMax(maxMemory);
        memory.setMajorTickUnit(1024);
        memory.setMinorTickCount(1);
        memory.setSnapToTicks(true);
        memory.setBlockIncrement(512);
        memory.valueProperty().addListener((_, _, value) -> {
            memoryLabel.setText(Formats.memory(value.intValue()));
            changed();
        });
        renderDistance.setMajorTickUnit(2);
        renderDistance.setMinorTickCount(1);
        renderDistance.setSnapToTicks(true);
        renderDistance.valueProperty().addListener((_, _, value) -> {
            distanceLabel.setText(value.intValue() + " chunks");
            changed();
        });
        HBox.setHgrow(memory, Priority.ALWAYS);
        HBox.setHgrow(renderDistance, Priority.ALWAYS);
        memoryLabel.setMinWidth(70);
        distanceLabel.setMinWidth(70);

        var grid = new GridPane(16, 8);
        grid.addRow(0, Ui.label("Minecraft", "field-label"), Ui.label("Loader", "field-label"), Ui.label("Versión del loader", "field-label"));
        grid.addRow(1, minecraftVersion, loader, loaderVersion);
        return Ui.card(Ui.sectionTitle("Juego"), grid, loaderHint,
                Ui.row(12, Ui.label("Memoria (RAM)", "field-label"), memory, memoryLabel),
                Ui.row(12, Ui.label("Distancia de render", "field-label"), renderDistance, distanceLabel));
    }

    private Node contentCard() {
        modSearch.setPromptText("Filtrar mods…");
        modSearch.setLeft(Ui.icon(Feather.SEARCH, 14));
        modSearch.textProperty().addListener((_, _, _) -> applyModFilter());
        onlyCompatible.selectedProperty().addListener((_, _, _) -> applyModFilter());
        modList.setCellFactory(_ -> new ModCell());
        modList.setPrefHeight(360);
        modList.setPlaceholder(Ui.label("No hay mods en tu biblioteca.", Styles.TEXT_MUTED));
        modSearch.setPrefWidth(220);
        var modsToolbar = new javafx.scene.layout.FlowPane(8, 8, modSearch, onlyCompatible,
                Ui.button("Añadir dependencias", Feather.GIT_MERGE, this::addDependencies, Styles.BUTTON_OUTLINED, Styles.SMALL),
                Ui.button("Ninguno", null, () -> {
                    selectedMods.clear();
                    modList.refresh();
                    changed();
                }, Styles.FLAT, Styles.SMALL));
        modsTab.setContent(new VBox(10, modsToolbar, modList));

        packList.setCellFactory(_ -> new PackCell());
        packList.setPrefHeight(300);
        packList.setPlaceholder(Ui.label("No hay packs de texturas en tu biblioteca.", Styles.TEXT_MUTED));
        packOrderList.setCellFactory(_ -> new OrderCell());
        packOrderList.setPrefHeight(300);
        packOrderList.setPlaceholder(Ui.label("Marca packs a la izquierda.", Styles.TEXT_MUTED));
        var up = Ui.iconButton(Feather.ARROW_UP, "Subir prioridad", () -> movePack(-1));
        var down = Ui.iconButton(Feather.ARROW_DOWN, "Bajar prioridad", () -> movePack(1));
        var order = new VBox(8, Ui.row(8, Ui.label("Prioridad (arriba gana)", "field-label"), Ui.spacer(), up, down), packOrderList);
        HBox.setHgrow(packList, Priority.ALWAYS);
        HBox.setHgrow(order, Priority.ALWAYS);
        packsTab.setContent(new HBox(12, packList, order));

        shaderList.setCellFactory(_ -> new ShaderCell());
        shaderList.setPrefHeight(300);
        shaderList.getSelectionModel().selectedItemProperty().addListener((_, _, selected) -> {
            if (selected != null && !loading) {
                shader = selected;
                changed();
            }
        });
        shaderTab.setContent(new VBox(10, Ui.wrapped("Solo un shader puede estar activo. Necesita Iris (Fabric/Quilt) u Oculus (Forge/NeoForge).",
                Styles.TEXT_MUTED), shaderList));

        var tabs = new TabPane(modsTab, packsTab, shaderTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add(Styles.TABS_FLOATING);
        var context = session.context();
        modsTab.setGraphic(Ui.pixel(context.textures().item("diamond_pickaxe", 32), 16));
        packsTab.setGraphic(Ui.pixel(context.textures().item("painting", 32), 16));
        shaderTab.setGraphic(Ui.pixel(context.textures().item("ender_eye", 32), 16));
        return Ui.card(Ui.sectionTitle("Contenido"), tabs);
    }

    private Node actions() {
        var bar = Ui.row(10,
                Ui.button("Guardar", Feather.SAVE, this::save, Styles.BUTTON_OUTLINED),
                Ui.button("Duplicar", Feather.COPY, this::duplicate, Styles.FLAT),
                Ui.button("Eliminar", Feather.TRASH_2, this::delete, Styles.FLAT, Styles.DANGER),
                Ui.spacer(),
                Ui.button("Exportar al launcher", Feather.PLAY, this::export, Styles.ACCENT, Styles.LARGE));
        bar.getStyleClass().add("action-bar");
        return bar;
    }

    // ---------------------------------------------------------------- state

    private void load(Modpack value) {
        loading = true;
        modpack = value;
        name.setText(value.name());
        description.setText(value.description());
        icon.setValue(value.icon());
        minecraftVersion.getItems().setAll(value.minecraftVersion());
        minecraftVersion.setValue(value.minecraftVersion());
        loader.setValue(value.loader());
        loaderVersion.getItems().setAll(value.loaderVersion().isBlank() ? java.util.List.of() : java.util.List.of(value.loaderVersion()));
        loaderVersion.setValue(value.loaderVersion().isBlank() ? null : value.loaderVersion());
        memory.setValue(value.memoryMb());
        memoryLabel.setText(Formats.memory(value.memoryMb()));
        renderDistance.setValue(value.renderDistance());
        distanceLabel.setText(value.renderDistance() + " chunks");
        selectedMods.clear();
        selectedMods.addAll(value.mods());
        packOrder.setAll(value.resourcePacks());
        shader = value.shader();
        refreshLists();
        loading = false;
        loadMinecraftVersions();
        loadLoaderVersions();
        evaluate();
    }

    private Modpack current() {
        return new Modpack(modpack.id(), name.getText().strip(), description.getText().strip(),
                Optional.ofNullable(minecraftVersion.getValue()).orElse(modpack.minecraftVersion()),
                Optional.ofNullable(loader.getValue()).orElse(Loader.FABRIC),
                Optional.ofNullable(loaderVersion.getValue()).orElse(""),
                java.util.List.copyOf(selectedMods), java.util.List.copyOf(packOrder), shader,
                (int) memory.getValue(), (int) renderDistance.getValue(),
                Optional.ofNullable(icon.getValue()).orElse(Modpack.DEFAULT_ICON), modpack.createdAt(), modpack.updatedAt());
    }

    private void changed() {
        if (!loading) {
            debounce.playFromStart();
        }
    }

    private void loadMinecraftVersions() {
        Async.run(() -> session.context().versions().releases(), releases -> {
            var current = minecraftVersion.getValue();
            loading = true;
            minecraftVersion.getItems().setAll(releases);
            if (current != null && !current.isBlank() && !releases.contains(current)) {
                minecraftVersion.getItems().addFirst(current);
            }
            minecraftVersion.setValue(current == null || current.isBlank() ? releases.stream().findFirst().orElse(null) : current);
            loading = false;
        }, session.notifier()::error);
    }

    private void loadLoaderVersions() {
        var selectedLoader = loader.getValue();
        var mc = minecraftVersion.getValue();
        if (selectedLoader == null || mc == null) {
            return;
        }
        loaderVersion.setDisable(!selectedLoader.supportsMods());
        loaderHint.setText(switch (selectedLoader) {
            case VANILLA -> "Vanilla no admite mods ni shaders; solo packs de texturas.";
            case FABRIC, QUILT -> "Moodland instalará " + selectedLoader.displayName() + " en el launcher automáticamente al exportar.";
            case FORGE, NEOFORGE -> "Instala " + selectedLoader.displayName() + " para " + mc
                    + " con su instalador oficial; aquí aparecerán las versiones instaladas.";
            case UNKNOWN -> "";
        });
        Async.run(() -> session.context().versions().loaderVersions(selectedLoader, mc), versions -> {
            var previous = loaderVersion.getValue();
            var wasLoading = loading;
            loading = true;
            loaderVersion.getItems().setAll(versions);
            loaderVersion.setValue(previous != null && versions.contains(previous) ? previous : versions.stream().findFirst().orElse(null));
            loading = wasLoading;
            changed();
        }, session.notifier()::error);
    }

    private void refreshLists() {
        var wasLoading = loading;
        loading = true;
        applyModFilter();
        modList.refresh();
        packList.getItems().setAll(session.library().filtered(item -> item.type() == ContentType.RESOURCE_PACK));
        var shaders = new java.util.ArrayList<String>();
        shaders.add("");
        session.library().stream().filter(item -> item.type() == ContentType.SHADER).map(ContentItem::fileName).forEach(shaders::add);
        shaderList.getItems().setAll(shaders);
        shaderList.getSelectionModel().select(shaders.contains(shader) ? shader : "");
        packOrderList.refresh();
        updateTabTitles();
        loading = wasLoading;
    }

    private void applyModFilter() {
        var query = modSearch.getText().strip().toLowerCase(Locale.ROOT);
        var compatibleOnly = onlyCompatible.isSelected();
        modItems.setPredicate(item -> (query.isEmpty() || (item.displayName() + " " + item.id()).toLowerCase(Locale.ROOT).contains(query))
                && (!compatibleOnly || fit(item) != Fit.INCOMPATIBLE || selectedMods.contains(item.fileName())));
    }

    private void updateTabTitles() {
        modsTab.setText("Mods (%d/%d)".formatted(selectedMods.size(), session.count(ContentType.MOD)));
        packsTab.setText("Texturas (%d/%d)".formatted(packOrder.size(), session.count(ContentType.RESOURCE_PACK)));
        shaderTab.setText(shader.isBlank() ? "Shader (ninguno)" : "Shader (1)");
    }

    /** Quick per-item verdict shown next to each mod while choosing. */
    private Fit fit(ContentItem item) {
        var target = Optional.ofNullable(loader.getValue()).orElse(Loader.FABRIC);
        var mc = minecraftVersion.getValue();
        if (item.loader() != Loader.UNKNOWN && !target.canRun(item.loader())) {
            return Fit.INCOMPATIBLE;
        }
        if (mc == null) {
            return Fit.UNKNOWN;
        }
        var declared = item.dependencies().stream().filter(d -> d.modId().equals("minecraft")).findFirst();
        if (declared.isPresent()) {
            return VersionPredicate.matchesAny(declared.get().ranges(), mc) ? Fit.COMPATIBLE : Fit.INCOMPATIBLE;
        }
        return item.onlineInfo().map(OnlineInfo::gameVersions).filter(v -> !v.isEmpty())
                .map(v -> v.contains(mc) ? Fit.COMPATIBLE : Fit.INCOMPATIBLE).orElse(Fit.UNKNOWN);
    }

    private void movePack(int delta) {
        var index = packOrderList.getSelectionModel().getSelectedIndex();
        var target = index + delta;
        if (index < 0 || target < 0 || target >= packOrder.size()) {
            return;
        }
        var file = packOrder.remove(index);
        packOrder.add(target, file);
        packOrderList.getSelectionModel().select(target);
        changed();
    }

    private void addDependencies() {
        var before = selectedMods.size();
        var resolved = session.modpackService().addMissingDependencies(current());
        selectedMods.clear();
        selectedMods.addAll(resolved.mods());
        modList.refresh();
        changed();
        var added = selectedMods.size() - before;
        if (added > 0) {
            session.notifier().success("Se añadieron " + Formats.plural(added, "dependencia", "dependencias") + " de tu biblioteca.");
        } else {
            session.notifier().info("No hay dependencias faltantes que estén en tu biblioteca. Búscalas en Explorar.");
        }
    }

    // ---------------------------------------------------------------- evaluation

    private void evaluate() {
        updateTabTitles();
        evaluation = session.modpackService().evaluate(current(), session.hardware().get());
        renderIssues(evaluation);
        renderPerformance(evaluation.estimate());
    }

    private void renderIssues(ModpackEvaluation result) {
        issuesBox.getChildren().clear();
        var summary = Ui.row(6,
                Ui.badge(Formats.plural(result.count(Severity.ERROR), "error", "errores"), result.count(Severity.ERROR) > 0 ? "danger" : "muted"),
                Ui.badge(Formats.plural(result.count(Severity.WARNING), "aviso", "avisos"), result.count(Severity.WARNING) > 0 ? "warning" : "muted"),
                Ui.badge(Formats.plural(result.count(Severity.INFO), "sugerencia", "sugerencias"), "muted"));
        issuesBox.getChildren().add(summary);
        if (result.issues().isEmpty()) {
            var ok = Ui.row(10, Ui.pixel(session.context().textures().item("emerald", 32), 28),
                    Ui.wrapped(result.items().isEmpty() ? "Añade mods, texturas o un shader para evaluar el modpack."
                            : "¡Todo es compatible! Puedes exportarlo al launcher.", "ok-text"));
            ok.getStyleClass().addAll("issue-row", "ok");
            issuesBox.getChildren().add(ok);
            return;
        }
        result.issues().forEach(issue -> issuesBox.getChildren().add(issueRow(issue)));
    }

    private static Node issueRow(Issue issue) {
        var glyph = Ui.icon(switch (issue.severity()) {
            case ERROR -> Feather.X_CIRCLE;
            case WARNING -> Feather.ALERT_TRIANGLE;
            case INFO -> Feather.INFO;
        }, 18);
        var texts = new VBox(2, Ui.label(issue.subject(), Styles.TEXT_BOLD), Ui.wrapped(issue.message(), Styles.TEXT_SMALL));
        HBox.setHgrow(texts, Priority.ALWAYS);
        var row = new HBox(10, glyph, texts);
        row.setAlignment(Pos.TOP_LEFT);
        row.getStyleClass().addAll("issue-row", issue.severity().name().toLowerCase(Locale.ROOT));
        return row;
    }

    private void renderPerformance(FpsEstimate estimate) {
        performanceBox.getChildren().clear();
        var hardware = session.hardware().get();
        if (estimate == null || hardware == null) {
            performanceBox.getChildren().add(Ui.label("Detectando tu hardware…", Styles.TEXT_MUTED));
            return;
        }
        var fps = Ui.label(String.valueOf(estimate.averageFps()), "fps-value");
        var verdict = Ui.badge(estimate.verdict().label(), "verdict-" + estimate.verdict().name().toLowerCase(Locale.ROOT));
        var headline = Ui.row(10, fps, new VBox(2, Ui.label("FPS promedio", Styles.TEXT_MUTED),
                Ui.label("entre " + estimate.minFps() + " y " + estimate.maxFps(), Styles.TEXT_SMALL)), Ui.spacer(), verdict);
        var advice = Ui.wrapped(estimate.verdict().advice(), Styles.TEXT_MUTED);

        var configured = (int) memory.getValue();
        var ratio = Math.min(1.0, (double) estimate.requiredMemoryMb() / Math.max(1, configured));
        var memoryBar = new ProgressBar(ratio);
        memoryBar.setMaxWidth(Double.MAX_VALUE);
        memoryBar.getStyleClass().add(ratio >= 1 ? Styles.DANGER : ratio > 0.85 ? Styles.WARNING : Styles.SUCCESS);
        var memoryText = Ui.wrapped("Necesita ~%s · asignados %s · recomendados %s de %s"
                .formatted(Formats.memory(estimate.requiredMemoryMb()), Formats.memory(configured),
                        Formats.memory(estimate.recommendedMemoryMb()), Formats.memory(hardware.totalMemoryMb())), Styles.TEXT_SMALL);
        var useRecommended = Ui.button("Usar recomendado", Feather.CPU, () -> memory.setValue(estimate.recommendedMemoryMb()),
                Styles.FLAT, Styles.SMALL);

        var notes = new VBox(4);
        estimate.notes().forEach(note -> notes.getChildren().add(Ui.wrapped("• " + note, Styles.TEXT_SMALL, Styles.TEXT_MUTED)));
        performanceBox.getChildren().addAll(headline, advice, Ui.label("Memoria", "field-label"), memoryBar,
                memoryText, useRecommended, Ui.label("GPU usada: " + estimate.gpuUsed(), Styles.TEXT_SMALL), notes);
    }

    // ---------------------------------------------------------------- actions

    private void save() {
        try {
            modpack = session.modpackService().save(current());
            session.notifier().success("Guardado «" + modpack.name() + "»");
            onSaved.accept(modpack);
        } catch (IllegalArgumentException e) {
            session.notifier().error(e.getMessage());
        }
    }

    private void duplicate() {
        var copy = session.modpackService().duplicate(current());
        session.notifier().success("Creada una copia: «" + copy.name() + "»");
        onSaved.accept(copy);
    }

    private void delete() {
        if (Dialogs.confirm(root, "Eliminar «" + modpack.name() + "»", "Se borrará el modpack de Moodland. "
                + "La instalación exportada al launcher (si existe) no se toca.", "Eliminar")) {
            session.modpackService().delete(modpack);
            onDeleted.accept(modpack);
        }
    }

    private void export() {
        var pack = current();
        evaluate();
        if (evaluation.hasErrors() && !Dialogs.confirm(root, "El modpack tiene errores",
                "Hay %d errores de compatibilidad: es probable que Minecraft no arranque. ¿Exportar de todos modos?"
                        .formatted(evaluation.count(Severity.ERROR)), "Exportar igualmente")) {
            return;
        }
        session.notifier().info("Exportando «" + pack.name() + "» al launcher…");
        Async.run(() -> session.modpackService().export(pack), result -> {
            modpack = session.modpackService().list().stream().filter(m -> m.id().equals(pack.id())).findFirst().orElse(pack);
            onSaved.accept(modpack);
            Dialogs.info(root, "¡Listo para jugar!", """
                    «%s» ya está en el launcher oficial de Minecraft.

                    1. Abre el launcher (o reinícialo si estaba abierto).
                    2. Ve a «Instalaciones» y busca «%s».
                    3. Pulsa «Jugar».

                    Versión: %s
                    Carpeta del juego: %s
                    %s""".formatted(pack.name(), result.profileName(), result.versionId(), result.instanceDirectory(),
                    String.join("\n", result.notes())));
        }, session.notifier()::error);
    }

    // ---------------------------------------------------------------- cells

    private final class IconCell extends ListCell<String> {
        IconCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : item.replace('_', ' '));
            setGraphic(empty || item == null ? null : Ui.pixel(ContentIcons.launcherIcon(session.context(), item, 32), 20));
        }
    }

    private final class ModCell extends ListCell<ContentItem> {
        ModCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(ContentItem item, boolean empty) {
            super.updateItem(item, empty);
            setText(null);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            var check = new CheckBox();
            check.setSelected(selectedMods.contains(item.fileName()));
            check.setOnAction(_ -> {
                if (check.isSelected()) {
                    selectedMods.add(item.fileName());
                } else {
                    selectedMods.remove(item.fileName());
                }
                changed();
            });
            var fitBadge = switch (fit(item)) {
                case COMPATIBLE -> Ui.badge("✔ " + minecraftVersion.getValue(), "success");
                case INCOMPATIBLE -> Ui.badge("✖ No compatible", "danger");
                case UNKNOWN -> Ui.badge("? Sin datos", "muted");
            };
            var requires = item.dependencies().stream().map(Dependency::modId)
                    .filter(id -> !com.moodland.domain.compatibility.CompatibilityContext.PLATFORM_IDS.contains(id)).toList();
            var subtitle = "v" + item.version() + (requires.isEmpty() ? "" : " · requiere " + String.join(", ", requires));
            var texts = new VBox(1, Ui.label(item.displayName(), "item-title"), Ui.label(subtitle, Styles.TEXT_MUTED, Styles.TEXT_SMALL));
            HBox.setHgrow(texts, Priority.ALWAYS);
            var row = Ui.row(10, check, ContentIcons.view(session.context(), item, 28), texts, fitBadge);
            row.setOnMouseClicked(event -> {
                if (event.getTarget() != check) {
                    check.fire();
                }
            });
            setGraphic(row);
        }
    }

    private final class PackCell extends ListCell<ContentItem> {
        PackCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(ContentItem item, boolean empty) {
            super.updateItem(item, empty);
            setText(null);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            var check = new CheckBox();
            check.setSelected(packOrder.contains(item.fileName()));
            check.setOnAction(_ -> {
                if (check.isSelected()) {
                    packOrder.addFirst(item.fileName());
                } else {
                    packOrder.remove(item.fileName());
                }
                changed();
            });
            var formats = item.packFormatRange().map(range -> "formato " + range).orElse("formato desconocido");
            var texts = new VBox(1, Ui.label(item.displayName(), "item-title"), Ui.label(formats, Styles.TEXT_MUTED, Styles.TEXT_SMALL));
            HBox.setHgrow(texts, Priority.ALWAYS);
            setGraphic(Ui.row(10, check, ContentIcons.view(session.context(), item, 28), texts));
        }
    }

    private final class OrderCell extends ListCell<String> {
        OrderCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(String file, boolean empty) {
            super.updateItem(file, empty);
            setGraphic(null);
            setText(empty || file == null ? null : (getIndex() + 1) + ".  "
                    + session.context().library().find(ContentType.RESOURCE_PACK, file).map(ContentItem::displayName).orElse(file));
        }
    }

    private final class ShaderCell extends ListCell<String> {
        ShaderCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(String file, boolean empty) {
            super.updateItem(file, empty);
            setText(null);
            if (empty || file == null) {
                setGraphic(null);
                return;
            }
            if (file.isBlank()) {
                setGraphic(Ui.row(10, Ui.pixel(session.context().textures().item("barrier", 32), 28), Ui.label("Sin shader", "item-title")));
                return;
            }
            var item = session.context().library().find(ContentType.SHADER, file);
            var name = item.map(ContentItem::displayName).orElse(file);
            var impact = item.map(com.moodland.domain.performance.ImpactCatalog::shaderMultiplier)
                    .map(multiplier -> "≈ −" + Math.round((1 - multiplier) * 100) + "% FPS").orElse("");
            setGraphic(Ui.row(10, Ui.pixel(session.context().textures().item("ender_eye", 32), 28),
                    new VBox(1, Ui.label(name, "item-title"), Ui.label(impact, Styles.TEXT_MUTED, Styles.TEXT_SMALL))));
        }
    }
}

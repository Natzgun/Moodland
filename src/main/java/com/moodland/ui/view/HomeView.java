package com.moodland.ui.view;

import atlantafx.base.theme.Styles;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.performance.FpsEstimator;
import com.moodland.domain.performance.GpuRating;
import com.moodland.ui.Session;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;

/** Dashboard: greeting, counters, hardware summary and quick actions. */
final class HomeView implements View {

    private final Session session;
    private final Navigator navigator;
    private final ScrollPane root = new ScrollPane();
    private final Label latestVersion = Ui.label("Consultando versiones…", "hero-chip");
    private final VBox hardwareCard = Ui.card();
    private final VBox recentCard = Ui.card();
    private final HBox stats = new HBox(16);

    HomeView(Session session, Navigator navigator) {
        this.session = session;
        this.navigator = navigator;
        var page = new VBox(22, hero(), stats, Ui.row(16, quickActions(), hardwareCard), recentCard);
        page.getStyleClass().add("page");
        HBox.setHgrow(hardwareCard, Priority.ALWAYS);
        root.setContent(page);
        root.setFitToWidth(true);
        root.getStyleClass().add("page-scroll");
        session.library().addListener((javafx.collections.ListChangeListener<? super com.moodland.domain.model.ContentItem>) _ -> renderStats());
        session.modpacks().addListener((javafx.collections.ListChangeListener<? super Modpack>) _ -> {
            renderStats();
            renderRecent();
        });
        session.hardware().addListener((_, _, _) -> renderHardware());
        renderStats();
        renderHardware();
        renderRecent();
        Async.run(() -> session.context().versions().releases(), releases -> latestVersion.setText(releases.isEmpty()
                ? "Sin datos de versiones" : "Última versión de Minecraft: " + releases.getFirst()), _ -> latestVersion.setText("Sin conexión"));
    }

    @Override
    public Node root() {
        return root;
    }

    private Node hero() {
        var context = session.context();
        var hero = new StackPane();
        hero.getStyleClass().add("hero");
        hero.setMinHeight(210);
        var picture = new Region();
        context.textures().panorama(1).ifPresent(image -> picture.setBackground(new Background(new BackgroundImage(image,
                BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER,
                new BackgroundSize(1, 1, true, true, false, true)))));
        var shade = new Region();
        shade.getStyleClass().add("hero-shade");
        var installation = context.minecraft().exists()
                ? "Minecraft detectado en " + context.minecraft().directory()
                : "No se encontró .minecraft (configúralo en Ajustes)";
        var text = new VBox(10,
                Ui.label("¡Hola, " + session.account().get().displayName() + "!", "hero-title"),
                Ui.wrapped("Arma tus modpacks, comprueba que todo sea compatible y juega desde el launcher oficial.", "hero-text"),
                Ui.row(8, latestVersion, Ui.label(installation, "hero-chip")));
        text.setPadding(new Insets(28, 32, 28, 32));
        text.setAlignment(Pos.BOTTOM_LEFT);
        hero.getChildren().addAll(picture, shade, text);
        var clip = new Rectangle();
        clip.setArcWidth(36);
        clip.setArcHeight(36);
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        hero.setClip(clip);
        return hero;
    }

    private void renderStats() {
        var textures = session.context().textures();
        stats.getChildren().setAll(
                stat(textures.item("diamond_pickaxe", 48), session.count(ContentType.MOD), "Mods", Page.LIBRARY),
                stat(textures.item("painting", 48), session.count(ContentType.RESOURCE_PACK), "Packs de texturas", Page.LIBRARY),
                stat(textures.item("ender_eye", 48), session.count(ContentType.SHADER), "Shaders", Page.LIBRARY),
                stat(textures.block("crafting_table_front", 48), session.modpacks().size(), "Modpacks", Page.MODPACKS));
    }

    private Node stat(Image icon, long value, String label, Page target) {
        var caption = Ui.wrapped(label, Styles.TEXT_MUTED);
        var card = Ui.card(Ui.row(14, Ui.pixel(icon, 40), new VBox(0, Ui.label(String.valueOf(value), "stat-value"), caption)));
        card.setMinWidth(150);
        card.getStyleClass().add("clickable");
        card.setOnMouseClicked(_ -> navigator.go(target));
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private Node quickActions() {
        var importButton = Ui.button("Importar desde .minecraft", Feather.DOWNLOAD, this::importFromMinecraft, Styles.BUTTON_OUTLINED);
        var buttons = new VBox(10,
                Ui.button("Crear un modpack", Feather.PLUS, () -> navigator.go(Page.MODPACKS), Styles.ACCENT),
                importButton,
                Ui.button("Explorar Modrinth", Feather.COMPASS, () -> navigator.go(Page.EXPLORE), Styles.BUTTON_OUTLINED));
        buttons.getChildren().forEach(node -> ((Region) node).setMaxWidth(Double.MAX_VALUE));
        var card = Ui.card(Ui.sectionTitle("Acciones rápidas"), buttons);
        card.setPrefWidth(320);
        card.setMinWidth(300);
        return card;
    }

    private void importFromMinecraft() {
        session.notifier().info("Importando tu contenido de .minecraft…");
        Async.run(() -> session.context().library().importFromMinecraft(), report -> {
            session.notifier().success("Importados " + Formats.plural(report.imported().size(), "elemento", "elementos")
                    + (report.skipped().isEmpty() ? "" : " · omitidos " + report.skipped().size()));
            session.reloadLibrary(true);
        }, session.notifier()::error);
    }

    private void renderHardware() {
        var hardware = session.hardware().get();
        hardwareCard.getChildren().setAll(Ui.row(10, Ui.pixel(session.context().textures().item("redstone", 32), 24),
                Ui.sectionTitle("Tu equipo")));
        if (hardware == null) {
            hardwareCard.getChildren().add(Ui.label("Detectando hardware…", Styles.TEXT_MUTED));
            return;
        }
        var vanilla = new FpsEstimator().estimate(hardware, List.of(), 12);
        var sodium = new FpsEstimator().estimate(hardware, List.of(com.moodland.domain.model.ContentItem
                .builder(ContentType.MOD, "sodium").name("Sodium").build()), 12);
        hardwareCard.getChildren().addAll(
                spec("Procesador", hardware.cpuName() + " · " + hardware.physicalCores() + " núcleos / " + hardware.logicalCores() + " hilos"),
                spec("Gráfica", GpuRating.best(hardware.gpus()).name()),
                spec("Memoria", Formats.memory(hardware.totalMemoryMb())),
                new javafx.scene.layout.FlowPane(8, 8, Ui.badge("Vanilla ≈ " + vanilla.averageFps() + " FPS", "muted"),
                        Ui.badge("Con Sodium ≈ " + sodium.averageFps() + " FPS", "success"),
                        Ui.button("Ver detalle", Feather.ARROW_RIGHT, () -> navigator.go(Page.PERFORMANCE), Styles.FLAT)));
    }

    private static Node spec(String name, String value) {
        var label = Ui.label(name, "spec-name");
        label.setMinWidth(100);
        return Ui.row(12, label, Ui.wrapped(value, "spec-value"));
    }

    private void renderRecent() {
        var context = session.context();
        recentCard.getChildren().setAll(Ui.row(10, Ui.sectionTitle("Modpacks recientes"), Ui.spacer(),
                Ui.button("Ver todos", Feather.ARROW_RIGHT, () -> navigator.go(Page.MODPACKS), Styles.FLAT)));
        if (session.modpacks().isEmpty()) {
            recentCard.getChildren().add(Ui.label("Aún no tienes modpacks. ¡Crea el primero!", Styles.TEXT_MUTED));
            return;
        }
        session.modpacks().stream().limit(4).forEach(modpack -> {
            var row = Ui.row(14, Ui.pixel(ContentIcons.launcherIcon(context, modpack.icon(), 32), 32),
                    new VBox(2, Ui.label(modpack.name(), "item-title"), Ui.label(describe(modpack), Styles.TEXT_MUTED)));
            row.getStyleClass().add("list-row");
            row.setOnMouseClicked(_ -> navigator.go(Page.MODPACKS));
            recentCard.getChildren().add(row);
        });
    }

    static String describe(Modpack modpack) {
        return "%s · %s · %s · %s".formatted(modpack.minecraftVersion(), modpack.loader().displayName(),
                Formats.plural(modpack.mods().size(), "mod", "mods"),
                modpack.hasShader() ? "con shader" : "sin shader");
    }
}

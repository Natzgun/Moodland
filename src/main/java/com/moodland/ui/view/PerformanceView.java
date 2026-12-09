package com.moodland.ui.view;

import atlantafx.base.theme.Styles;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.performance.CpuRating;
import com.moodland.domain.performance.FpsEstimate;
import com.moodland.domain.performance.GpuRating;
import com.moodland.domain.performance.HardwareProfile;
import com.moodland.ui.Session;
import com.moodland.ui.support.Formats;
import com.moodland.ui.support.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Instant;
import java.util.Locale;

/** Hardware details and a simulation of how each modpack would run. */
final class PerformanceView implements View {

    private static final String VANILLA = "vanilla";

    private final Session session;
    private final ScrollPane root = new ScrollPane();
    private final VBox hardwareCard = Ui.card();
    private final VBox simulationCard = Ui.card();
    private final ComboBox<Modpack> modpackChoice = new ComboBox<>();

    PerformanceView(Session session) {
        this.session = session;
        modpackChoice.setCellFactory(_ -> new ModpackCell());
        modpackChoice.setButtonCell(new ModpackCell());
        modpackChoice.valueProperty().addListener((_, _, _) -> renderSimulation());
        modpackChoice.setPrefWidth(300);
        var page = new VBox(18, new VBox(4, Ui.title("Rendimiento"),
                Ui.subtitle("Qué tiene tu equipo y cuántos FPS puedes esperar con cada modpack.")),
                Ui.row(16, hardwareCard, simulationCard),
                Ui.wrapped("Las cifras son estimaciones: combinan la potencia de tu CPU y GPU con el impacto típico de cada optimizador, "
                        + "shader, resolución de texturas y cantidad de mods. Sirven para comparar configuraciones, no son un benchmark.",
                        Styles.TEXT_MUTED, Styles.TEXT_SMALL));
        page.getStyleClass().add("page");
        hardwareCard.setPrefWidth(420);
        hardwareCard.setMinWidth(380);
        HBox.setHgrow(simulationCard, Priority.ALWAYS);
        ((HBox) page.getChildren().get(1)).setAlignment(Pos.TOP_LEFT);
        root.setContent(page);
        root.setFitToWidth(true);
        root.getStyleClass().add("page-scroll");
        session.hardware().addListener((_, _, _) -> render());
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        var vanilla = new Modpack(VANILLA, "Vanilla (sin contenido)", "", latestVersion(), Loader.VANILLA, "",
                java.util.List.of(), java.util.List.of(), "", Modpack.DEFAULT_MEMORY_MB, Modpack.DEFAULT_RENDER_DISTANCE,
                "Grass", Instant.EPOCH, Instant.EPOCH);
        var previous = modpackChoice.getValue();
        modpackChoice.getItems().setAll(vanilla);
        modpackChoice.getItems().addAll(session.modpacks());
        modpackChoice.setValue(previous == null ? modpackChoice.getItems().get(session.modpacks().isEmpty() ? 0 : 1)
                : modpackChoice.getItems().stream().filter(m -> m.id().equals(previous.id())).findFirst().orElse(vanilla));
        render();
    }

    private String latestVersion() {
        return session.modpacks().stream().map(Modpack::minecraftVersion).findFirst().orElse("1.21.1");
    }

    private void render() {
        renderHardware();
        renderSimulation();
    }

    private void renderHardware() {
        var hardware = session.hardware().get();
        hardwareCard.getChildren().setAll(Ui.row(10, Ui.pixel(session.context().textures().item("redstone", 32), 24), Ui.sectionTitle("Tu equipo")));
        if (hardware == null) {
            hardwareCard.getChildren().add(Ui.label("Detectando hardware…", Styles.TEXT_MUTED));
            return;
        }
        var bestGpu = GpuRating.best(hardware.gpus());
        hardwareCard.getChildren().addAll(
                spec("Procesador", hardware.cpuName()),
                spec("Núcleos", hardware.physicalCores() + " núcleos · " + hardware.logicalCores() + " hilos"
                        + (hardware.maxFrequencyMhz() > 0 ? String.format(Locale.ROOT, " · hasta %.1f GHz", hardware.maxFrequencyMhz() / 1000.0) : "")),
                spec("Memoria", Formats.memory(hardware.totalMemoryMb())),
                spec("Pantalla", hardware.screenWidth() + " × " + hardware.screenHeight()));
        var gpus = new VBox(6, Ui.label("Tarjetas gráficas", "spec-name"));
        hardware.gpus().forEach(gpu -> gpus.getChildren().add(Ui.row(8, Ui.wrapped(gpu, "spec-value"),
                gpu.equals(bestGpu.name()) ? Ui.badge("Usada por Minecraft", "success") : Ui.badge("Integrada / secundaria", "muted"))));
        hardwareCard.getChildren().addAll(gpus, score("Potencia de CPU para Minecraft", CpuRating.score(hardware)),
                score("Potencia de GPU para Minecraft", bestGpu.score()));
    }

    private static Node score(String label, int value) {
        var bar = new ProgressBar(value / 100.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add(value >= 60 ? Styles.SUCCESS : value >= 30 ? Styles.WARNING : Styles.DANGER);
        HBox.setHgrow(bar, Priority.ALWAYS);
        return new VBox(4, Ui.label(label, "field-label"), Ui.row(10, bar, Ui.label(value + "/100", Styles.TEXT_BOLD)));
    }

    private void renderSimulation() {
        var hardware = session.hardware().get();
        var modpack = modpackChoice.getValue();
        simulationCard.getChildren().setAll(Ui.row(10, Ui.pixel(session.context().textures().item("clock_00", 32), 24),
                Ui.sectionTitle("Simulación"), Ui.spacer(), modpackChoice));
        if (hardware == null || modpack == null) {
            simulationCard.getChildren().add(Ui.label("Esperando datos del hardware…", Styles.TEXT_MUTED));
            return;
        }
        var service = session.modpackService();
        var estimate = service.estimate(modpack, hardware, modpack.renderDistance());
        simulationCard.getChildren().addAll(summary(estimate, modpack), chart(modpack, hardware));
        var notes = new VBox(4);
        estimate.notes().forEach(note -> notes.getChildren().add(Ui.wrapped("• " + note, Styles.TEXT_SMALL, Styles.TEXT_MUTED)));
        simulationCard.getChildren().add(notes);
    }

    private static Node summary(FpsEstimate estimate, Modpack modpack) {
        var verdict = Ui.badge(estimate.verdict().label(), "verdict-" + estimate.verdict().name().toLowerCase(Locale.ROOT));
        return Ui.row(18, Ui.label(String.valueOf(estimate.averageFps()), "fps-value"),
                new VBox(2, Ui.label("FPS promedio a " + modpack.renderDistance() + " chunks", Styles.TEXT_MUTED),
                        Ui.label("Rango " + estimate.minFps() + " – " + estimate.maxFps() + " · RAM recomendada "
                                + Formats.memory(estimate.recommendedMemoryMb()), Styles.TEXT_SMALL)),
                Ui.spacer(), verdict);
    }

    private Node chart(Modpack modpack, HardwareProfile hardware) {
        var x = new NumberAxis("Distancia de render (chunks)", 2, 32, 2);
        var y = new NumberAxis();
        y.setLabel("FPS");
        var chart = new LineChart<>(x, y);
        chart.setCreateSymbols(true);
        chart.setAnimated(false);
        chart.setPrefHeight(300);
        chart.setLegendVisible(true);
        var service = session.modpackService();
        var selected = new XYChart.Series<Number, Number>();
        selected.setName(modpack.name());
        var reference = new XYChart.Series<Number, Number>();
        reference.setName("Vanilla");
        var vanilla = new Modpack(VANILLA, "Vanilla", "", modpack.minecraftVersion(), Loader.VANILLA, "", java.util.List.of(),
                java.util.List.of(), "", modpack.memoryMb(), 12, "Grass", Instant.EPOCH, Instant.EPOCH);
        for (int distance = 2; distance <= 32; distance += 2) {
            selected.getData().add(new XYChart.Data<>(distance, service.estimate(modpack, hardware, distance).averageFps()));
            reference.getData().add(new XYChart.Data<>(distance, service.estimate(vanilla, hardware, distance).averageFps()));
        }
        chart.getData().add(selected);
        if (!modpack.id().equals(VANILLA)) {
            chart.getData().add(reference);
        }
        return chart;
    }

    private static Node spec(String name, String value) {
        var label = Ui.label(name, "spec-name");
        label.setMinWidth(110);
        return Ui.row(12, label, Ui.wrapped(value, "spec-value"));
    }

    private final class ModpackCell extends ListCell<Modpack> {
        ModpackCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Modpack modpack, boolean empty) {
            super.updateItem(modpack, empty);
            setText(empty || modpack == null ? null : modpack.name());
            setGraphic(empty || modpack == null ? null : Ui.pixel(ContentIcons.launcherIcon(session.context(), modpack.icon(), 32), 18));
        }
    }
}

package com.moodland.ui.support;

import com.moodland.infrastructure.json.Json;
import com.moodland.infrastructure.launcher.MinecraftDirectory;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;

/**
 * Minecraft artwork read at runtime from the user's own installed game (nothing from Mojang is
 * bundled in Moodland). When the game is not installed, pixel-art placeholders are generated.
 */
public final class Textures {

    private static final String PANORAMA = "minecraft/textures/gui/title/background/panorama_%d.png";
    private static final int PIXEL = 16;

    private final MinecraftDirectory minecraft;
    private final Map<String, Image> cache = new ConcurrentHashMap<>();
    private final Map<String, Optional<Image>> sources = new ConcurrentHashMap<>();

    public Textures(MinecraftDirectory minecraft) {
        this.minecraft = minecraft;
    }

    public Image block(String name, int size) {
        return texture("block/" + name, size);
    }

    public Image item(String name, int size) {
        return texture("item/" + name, size);
    }

    /** Pixel-perfect scaled texture, e.g. {@code block/grass_block_side}. */
    public Image texture(String path, int size) {
        return cache.computeIfAbsent(path + "@" + size, _ -> scale(source(path).orElseGet(() -> placeholder(path)), size));
    }

    /** One face of the title screen panorama, if the game assets are installed. */
    public Optional<Image> panorama(int index) {
        return sources.computeIfAbsent("panorama" + index, _ -> readPanorama(index));
    }

    /**
     * A wide background picture: the game's panorama face when it is installed, otherwise
     * Moodland's own pixel-art landscape, so the screen is never left black.
     */
    public Image backdrop(int index) {
        return panorama(index).orElseGet(() -> cache.computeIfAbsent("landscape", _ -> landscape()));
    }

    private static Image landscape() {
        var width = 1280;
        var height = 720;
        var image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(),
                PixelLandscape.render(width, height, 2011), 0, width);
        return image;
    }

    private Optional<Image> source(String path) {
        return sources.computeIfAbsent(path, _ -> minecraft.newestClientJar().flatMap(jar -> readFromJar(jar,
                "assets/minecraft/textures/" + path + ".png")));
    }

    private static Optional<Image> readFromJar(Path jar, String entry) {
        try (var zip = new ZipFile(jar.toFile())) {
            var found = zip.getEntry(entry);
            if (found == null) {
                return Optional.empty();
            }
            try (var in = zip.getInputStream(found)) {
                var image = new Image(new ByteArrayInputStream(in.readAllBytes()));
                return image.isError() ? Optional.empty() : Optional.of(image);
            }
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private Optional<Image> readPanorama(int index) {
        var assets = minecraft.directory().resolve("assets");
        var key = PANORAMA.formatted(index);
        try (var indexes = Files.list(assets.resolve("indexes"))) {
            for (var file : indexes.filter(path -> path.toString().endsWith(".json")).sorted(java.util.Comparator.reverseOrder()).toList()) {
                var hash = Json.mapper().readTree(Files.readString(file)).path("objects").path(key).path("hash").asString();
                if (hash.length() == 40) {
                    var object = assets.resolve("objects").resolve(hash.substring(0, 2)).resolve(hash);
                    if (Files.isRegularFile(object)) {
                        try (var in = Files.newInputStream(object)) {
                            return Optional.of(new Image(in));
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException _) {
            // Not installed: the UI uses a gradient instead.
        }
        return Optional.empty();
    }

    /** Nearest-neighbour scaling of the first square frame, so pixels stay crisp. */
    private static Image scale(Image source, int size) {
        var frame = (int) Math.min(source.getWidth(), source.getHeight());
        var reader = source.getPixelReader();
        var target = new WritableImage(size, size);
        var writer = target.getPixelWriter();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                writer.setArgb(x, y, reader.getArgb(x * frame / size, y * frame / size));
            }
        }
        return target;
    }

    private static Image placeholder(String path) {
        var base = path.contains("grass") || path.contains("emerald") ? Color.web("#5d9b3a")
                : path.contains("dirt") || path.contains("planks") || path.contains("crafting") || path.contains("bookshelf") ? Color.web("#8a5a32")
                : path.contains("diamond") || path.contains("ender") ? Color.web("#3fc8c0")
                : path.contains("redstone") || path.contains("tnt") ? Color.web("#c0392b")
                : path.contains("gold") || path.contains("glowstone") || path.contains("clock") ? Color.web("#e1b12c")
                : Color.web("#7f8c8d");
        var random = new Random(path.hashCode());
        var image = new WritableImage(PIXEL, PIXEL);
        for (int y = 0; y < PIXEL; y++) {
            for (int x = 0; x < PIXEL; x++) {
                var shade = 0.75 + random.nextDouble() * 0.35;
                image.getPixelWriter().setColor(x, y, base.deriveColor(0, 1, shade, 1));
            }
        }
        return image;
    }
}

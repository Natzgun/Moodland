package com.moodland.infrastructure.launcher;

import com.moodland.domain.compatibility.SemVersion;
import com.moodland.domain.port.MinecraftInstallation;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.zip.ZipFile;

/** The {@code .minecraft} folder used by the official launcher. */
public final class MinecraftDirectory implements MinecraftInstallation {

    private final Supplier<Path> root;
    private final Map<String, Integer> packFormats = new ConcurrentHashMap<>();

    public MinecraftDirectory(Supplier<Path> root) {
        this.root = root;
    }

    /** Default location for the current operating system. */
    public static Path defaultLocation() {
        var override = System.getProperty("moodland.minecraft");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        var home = Path.of(System.getProperty("user.home"));
        var os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            var appData = System.getenv("APPDATA");
            return (appData != null ? Path.of(appData) : home.resolve("AppData/Roaming")).resolve(".minecraft");
        }
        if (os.contains("mac")) {
            return home.resolve("Library/Application Support/minecraft");
        }
        var flatpak = home.resolve(".var/app/com.mojang.Minecraft/.minecraft");
        return Files.isDirectory(flatpak) && !Files.isDirectory(home.resolve(".minecraft")) ? flatpak : home.resolve(".minecraft");
    }

    @Override
    public Path directory() {
        return root.get();
    }

    @Override
    public boolean exists() {
        return Files.isDirectory(directory());
    }

    public Path versionsDirectory() {
        return directory().resolve("versions");
    }

    public Path launcherProfiles() {
        return directory().resolve("launcher_profiles.json");
    }

    public Path instancesDirectory() {
        return directory().resolve("moodland").resolve("instances");
    }

    @Override
    public List<String> installedVersions() {
        if (!Files.isDirectory(versionsDirectory())) {
            return List.of();
        }
        try (var entries = Files.list(versionsDirectory())) {
            return entries.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(id -> Files.exists(versionsDirectory().resolve(id).resolve(id + ".json")))
                    .sorted(Comparator.reverseOrder())
                    .toList();
        } catch (IOException _) {
            return List.of();
        }
    }

    public boolean isInstalled(String versionId) {
        return Files.exists(versionsDirectory().resolve(versionId).resolve(versionId + ".json"));
    }

    /** Newest installed vanilla release with its client jar, used to borrow game textures. */
    public Optional<Path> newestClientJar() {
        return installedVersions().stream()
                .map(id -> Map.entry(id, SemVersion.parse(id)))
                .filter(entry -> entry.getValue().isPresent() && !entry.getValue().get().isPreRelease())
                .filter(entry -> Files.exists(clientJar(entry.getKey())))
                .max(Comparator.comparing(entry -> entry.getValue().get()))
                .map(entry -> clientJar(entry.getKey()));
    }

    private Path clientJar(String versionId) {
        return versionsDirectory().resolve(versionId).resolve(versionId + ".jar");
    }

    /** Reads only the profile name of the active account; tokens in that file are never touched. */
    @Override
    public Optional<String> activeProfileName() {
        var file = directory().resolve("launcher_accounts.json");
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            var root = Json.mapper().readTree(Files.readString(file));
            var active = root.path("activeAccountLocalId").asString();
            var name = root.path("accounts").path(active).path("minecraftProfile").path("name").asString();
            return name.isBlank() ? Optional.empty() : Optional.of(name);
        } catch (IOException | JacksonException _) {
            return Optional.empty();
        }
    }

    @Override
    public int resourcePackFormat(String minecraftVersion) {
        return packFormats.computeIfAbsent(minecraftVersion, this::readPackFormat);
    }

    private int readPackFormat(String version) {
        var jar = clientJar(version);
        if (!Files.isRegularFile(jar)) {
            return 0;
        }
        try (var zip = new ZipFile(jar.toFile())) {
            var entry = zip.getEntry("version.json");
            if (entry == null) {
                return 0;
            }
            try (var in = zip.getInputStream(entry)) {
                var packVersion = Json.mapper().readTree(in).path("pack_version");
                return packVersion.isNumber() ? packVersion.asInt() : packVersion.path("resource_major").asInt(packVersion.path("resource").asInt(0));
            }
        } catch (IOException | JacksonException _) {
            return 0;
        }
    }
}

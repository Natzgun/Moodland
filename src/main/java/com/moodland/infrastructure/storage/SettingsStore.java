package com.moodland.infrastructure.storage;

import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.UnaryOperator;

public final class SettingsStore {

    private final Path file;
    private volatile Settings current;

    public SettingsStore(Path file) {
        this.file = file;
        this.current = load(file);
    }

    public Settings get() {
        return current;
    }

    public synchronized Settings update(UnaryOperator<Settings> change) {
        current = change.apply(current);
        AtomicFiles.write(file, Json.mapper().writeValueAsBytes(current));
        return current;
    }

    private static Settings load(Path file) {
        if (!Files.exists(file)) {
            return Settings.defaults();
        }
        try {
            return Json.mapper().readValue(Files.readString(file), Settings.class);
        } catch (IOException | JacksonException _) {
            return Settings.defaults();
        }
    }
}

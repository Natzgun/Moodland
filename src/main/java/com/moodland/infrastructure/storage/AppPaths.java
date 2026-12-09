package com.moodland.infrastructure.storage;

import java.nio.file.Path;

/** Where Moodland keeps its data: {@code ~/.moodland} unless {@code -Dmoodland.home} says otherwise. */
public record AppPaths(Path home) {

    public static AppPaths detect() {
        var override = System.getProperty("moodland.home");
        return new AppPaths(override != null && !override.isBlank()
                ? Path.of(override).toAbsolutePath()
                : Path.of(System.getProperty("user.home"), ".moodland"));
    }

    public Path library() { return home.resolve("library"); }
    public Path cache() { return home.resolve("cache"); }
    public Path accounts() { return home.resolve("accounts.json"); }
    public Path settings() { return home.resolve("settings.json"); }

    public Path modpacks(String username) {
        return home.resolve("users").resolve(username.toLowerCase(java.util.Locale.ROOT)).resolve("modpacks");
    }
}

package com.moodland.infrastructure.storage;

/** User preferences that apply to the whole app. */
public record Settings(String minecraftDirectory, boolean darkTheme, String lastUsername) {

    public static Settings defaults() {
        return new Settings("", true, "");
    }

    public Settings withMinecraftDirectory(String value) {
        return new Settings(value, darkTheme, lastUsername);
    }

    public Settings withDarkTheme(boolean value) {
        return new Settings(minecraftDirectory, value, lastUsername);
    }

    public Settings withLastUsername(String value) {
        return new Settings(minecraftDirectory, darkTheme, value);
    }
}

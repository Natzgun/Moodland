package com.moodland.domain.model;

import java.util.Locale;
import java.util.Set;

/** Mod loaders a Minecraft installation can run. */
public enum Loader {
    VANILLA("Vanilla", "minecraft"),
    FABRIC("Fabric", "fabric"),
    QUILT("Quilt", "quilt"),
    FORGE("Forge", "forge"),
    NEOFORGE("NeoForge", "neoforge"),
    UNKNOWN("Desconocido", "unknown");

    private final String displayName;
    private final String modrinthId;

    Loader(String displayName, String modrinthId) {
        this.displayName = displayName;
        this.modrinthId = modrinthId;
    }

    public String displayName() { return displayName; }
    public String modrinthId() { return modrinthId; }

    /** Loaders whose mods this loader is able to run. */
    public Set<Loader> runnableMods() {
        return switch (this) {
            case QUILT -> Set.of(QUILT, FABRIC);
            case FABRIC, FORGE, NEOFORGE -> Set.of(this);
            case VANILLA, UNKNOWN -> Set.of();
        };
    }

    public boolean canRun(Loader modLoader) {
        return runnableMods().contains(modLoader);
    }

    public boolean supportsMods() {
        return !runnableMods().isEmpty();
    }

    /** Loaders that a user can pick for a modpack. */
    public static Loader[] selectable() {
        return new Loader[]{VANILLA, FABRIC, QUILT, FORGE, NEOFORGE};
    }

    public static Loader fromModrinth(String id) {
        var normalized = id.toLowerCase(Locale.ROOT);
        for (var loader : values()) {
            if (loader.modrinthId.equals(normalized)) {
                return loader;
            }
        }
        return UNKNOWN;
    }

    @Override
    public String toString() {
        return displayName;
    }
}

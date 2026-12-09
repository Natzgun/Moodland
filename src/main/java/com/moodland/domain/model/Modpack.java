package com.moodland.domain.model;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * A user-defined combination of library content that can be exported to the official launcher.
 * Content is referenced by file name inside the library; resource packs are ordered from the
 * highest priority (first) to the lowest.
 */
public record Modpack(
        String id,
        String name,
        String description,
        String minecraftVersion,
        Loader loader,
        String loaderVersion,
        List<String> mods,
        List<String> resourcePacks,
        String shader,
        int memoryMb,
        int renderDistance,
        String icon,
        Instant createdAt,
        Instant updatedAt) {

    public static final int DEFAULT_MEMORY_MB = 4096;
    public static final int DEFAULT_RENDER_DISTANCE = 12;
    public static final String DEFAULT_ICON = "Grass";

    public Modpack {
        mods = List.copyOf(mods);
        resourcePacks = List.copyOf(resourcePacks);
        shader = shader == null ? "" : shader;
        description = description == null ? "" : description;
        loaderVersion = loaderVersion == null ? "" : loaderVersion;
    }

    public static Modpack create(String name, String minecraftVersion, Loader loader, Instant now) {
        return new Modpack(UUID.randomUUID().toString(), name, "", minecraftVersion, loader, "", List.of(), List.of(),
                "", DEFAULT_MEMORY_MB, DEFAULT_RENDER_DISTANCE, DEFAULT_ICON, now, now);
    }

    public GameTarget target(int resourcePackFormat) {
        return new GameTarget(minecraftVersion, loader, loaderVersion, resourcePackFormat);
    }

    public boolean hasShader() {
        return !shader.isBlank();
    }

    public int contentCount() {
        return mods.size() + resourcePacks.size() + (hasShader() ? 1 : 0);
    }

    /** File-system friendly identifier, stable for the lifetime of the modpack. */
    public String slug() {
        var ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        var base = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        var prefix = base.isEmpty() ? "modpack" : base.substring(0, Math.min(base.length(), 40));
        return prefix + "-" + id.substring(0, Math.min(8, id.length()));
    }

    public Modpack copyAsNew(String newName, Instant now) {
        return new Modpack(UUID.randomUUID().toString(), newName, description, minecraftVersion, loader, loaderVersion,
                mods, resourcePacks, shader, memoryMb, renderDistance, icon, now, now);
    }

    public Modpack touched(Instant now) {
        return new Modpack(id, name, description, minecraftVersion, loader, loaderVersion, mods, resourcePacks, shader,
                memoryMb, renderDistance, icon, createdAt, now);
    }

    public Modpack withMods(List<String> newMods) {
        return new Modpack(id, name, description, minecraftVersion, loader, loaderVersion, newMods, resourcePacks,
                shader, memoryMb, renderDistance, icon, createdAt, updatedAt);
    }
}

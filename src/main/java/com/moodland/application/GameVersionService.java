package com.moodland.application;

import com.moodland.domain.compatibility.SemVersion;
import com.moodland.domain.model.Loader;
import com.moodland.domain.port.GameVersionCatalog;
import com.moodland.domain.port.MinecraftInstallation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Minecraft and loader versions, combining public APIs with what is installed locally. */
public final class GameVersionService {

    private static final Pattern FABRIC_ID = Pattern.compile("fabric-loader-(.+)-(.+)");
    private static final Pattern QUILT_ID = Pattern.compile("quilt-loader-(.+)-(.+)");

    private final GameVersionCatalog catalog;
    private final MinecraftInstallation minecraft;

    public GameVersionService(GameVersionCatalog catalog, MinecraftInstallation minecraft) {
        this.catalog = catalog;
        this.minecraft = minecraft;
    }

    /** Releases newest first; works offline with the installed versions. */
    public List<String> releases() {
        var versions = new LinkedHashSet<String>();
        try {
            versions.addAll(catalog.minecraftReleases());
        } catch (RuntimeException _) {
            // offline: fall back to local versions below
        }
        minecraft.installedVersions().stream()
                .filter(id -> SemVersion.parse(id).filter(v -> !v.isPreRelease()).isPresent())
                .forEach(versions::add);
        return versions.stream()
                .sorted(Comparator.comparing((String id) -> SemVersion.parse(id).orElse(new SemVersion(List.of(0), List.of()))).reversed())
                .toList();
    }

    public List<String> loaderVersions(Loader loader, String minecraftVersion) {
        return switch (loader) {
            case FABRIC -> withLocal(loader, minecraftVersion, FABRIC_ID);
            case QUILT -> withLocal(loader, minecraftVersion, QUILT_ID);
            case FORGE, NEOFORGE -> minecraft.installedVersions().stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).contains(loader.modrinthId()) && id.contains(minecraftVersion))
                    .filter(id -> loader == Loader.NEOFORGE || !id.toLowerCase(Locale.ROOT).contains("neoforge"))
                    .toList();
            case VANILLA, UNKNOWN -> List.of();
        };
    }

    private List<String> withLocal(Loader loader, String minecraftVersion, Pattern localId) {
        var versions = new ArrayList<String>();
        try {
            versions.addAll(catalog.loaderVersions(loader, minecraftVersion));
        } catch (RuntimeException _) {
            // offline
        }
        minecraft.installedVersions().stream()
                .map(localId::matcher)
                .filter(matcher -> matcher.matches() && matcher.group(2).equals(minecraftVersion))
                .map(matcher -> matcher.group(1))
                .filter(version -> !versions.contains(version))
                .forEach(versions::add);
        return versions;
    }
}

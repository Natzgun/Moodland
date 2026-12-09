package com.moodland.infrastructure.api;

import com.moodland.domain.model.Loader;
import com.moodland.domain.port.GameVersionCatalog;
import com.moodland.infrastructure.cache.DiskCache;
import com.moodland.infrastructure.http.HttpJsonClient;
import tools.jackson.core.type.TypeReference;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Minecraft releases from Mojang's piston-meta, loader versions from Fabric Meta and Quilt Meta. */
public final class PublicGameVersionCatalog implements GameVersionCatalog {

    private static final String MOJANG_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final Duration TTL = Duration.ofHours(6);
    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() { };

    private final HttpJsonClient http;
    private final DiskCache cache;

    public PublicGameVersionCatalog(HttpJsonClient http, DiskCache cache) {
        this.http = http;
        this.cache = cache;
    }

    @Override
    public List<String> minecraftReleases() {
        return cache.getOrLoad("mojang", "releases", TTL, STRINGS, () -> {
            var releases = new ArrayList<String>();
            for (var version : http.get(URI.create(MOJANG_MANIFEST)).path("versions")) {
                if ("release".equals(version.path("type").asString())) {
                    releases.add(version.path("id").asString());
                }
            }
            return releases;
        });
    }

    @Override
    public List<String> loaderVersions(Loader loader, String minecraftVersion) {
        var url = switch (loader) {
            case FABRIC -> "https://meta.fabricmc.net/v2/versions/loader/" + Urls.safeVersion(minecraftVersion);
            case QUILT -> "https://meta.quiltmc.org/v3/versions/loader/" + Urls.safeVersion(minecraftVersion);
            default -> null;
        };
        if (url == null) {
            return List.of();
        }
        return cache.getOrLoad("loader-versions", url, TTL, STRINGS, () -> {
            var stable = new ArrayList<String>();
            var unstable = new ArrayList<String>();
            for (var entry : http.get(URI.create(url))) {
                var info = entry.path("loader");
                var version = info.path("version").asString();
                var isStable = info.path("stable").asBoolean(!version.contains("beta") && !version.contains("-"));
                (isStable ? stable : unstable).add(version);
            }
            stable.addAll(unstable);
            return stable;
        });
    }
}

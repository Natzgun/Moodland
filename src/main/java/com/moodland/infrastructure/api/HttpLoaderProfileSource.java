package com.moodland.infrastructure.api;

import com.moodland.domain.model.Loader;
import com.moodland.infrastructure.http.HttpJsonClient;
import com.moodland.infrastructure.launcher.LoaderProfileSource;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.util.Optional;

/** Launcher profiles published by Fabric Meta and Quilt Meta (what their installers write). */
public final class HttpLoaderProfileSource implements LoaderProfileSource {

    private final HttpJsonClient http;

    public HttpLoaderProfileSource(HttpJsonClient http) {
        this.http = http;
    }

    @Override
    public Optional<JsonNode> profile(Loader loader, String minecraftVersion, String loaderVersion) {
        var base = switch (loader) {
            case FABRIC -> "https://meta.fabricmc.net/v2/versions/loader/";
            case QUILT -> "https://meta.quiltmc.org/v3/versions/loader/";
            default -> null;
        };
        if (base == null) {
            return Optional.empty();
        }
        var url = base + Urls.safeVersion(minecraftVersion) + "/" + Urls.safeVersion(loaderVersion) + "/profile/json";
        return http.getOptional(URI.create(url));
    }
}

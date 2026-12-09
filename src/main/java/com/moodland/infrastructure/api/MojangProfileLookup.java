package com.moodland.infrastructure.api;

import com.moodland.domain.port.ProfileLookup;
import com.moodland.infrastructure.cache.DiskCache;
import com.moodland.infrastructure.http.HttpJsonClient;
import tools.jackson.core.type.TypeReference;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Mojang's public profile API: confirms that a premium name exists. */
public final class MojangProfileLookup implements ProfileLookup {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final TypeReference<Optional<MinecraftProfile>> TYPE = new TypeReference<>() { };

    private final HttpJsonClient http;
    private final DiskCache cache;

    public MojangProfileLookup(HttpJsonClient http, DiskCache cache) {
        this.http = http;
        this.cache = cache;
    }

    @Override
    public Optional<MinecraftProfile> find(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            return Optional.empty();
        }
        return cache.getOrLoad("mojang-profile", name.toLowerCase(Locale.ROOT), Duration.ofDays(1), TYPE, () ->
                http.getOptional(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                        .map(json -> new MinecraftProfile(json.path("id").asString(), json.path("name").asString())));
    }
}

package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Dependency;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.ProvidedMod;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads {@code quilt.mod.json}. */
public final class QuiltModReader implements ContentReader {

    @Override
    public Optional<ContentItem.Builder> read(ZipContent zip) {
        return zip.text("quilt.mod.json").flatMap(json -> {
            try {
                return Optional.of(toItem(Json.lenient().readTree(json)));
            } catch (JacksonException _) {
                return Optional.empty();
            }
        });
    }

    private static ContentItem.Builder toItem(JsonNode root) {
        var loader = root.path("quilt_loader");
        var metadata = loader.path("metadata");
        var id = Json.text(loader, "id");
        var version = Json.text(loader, "version");
        var builder = ContentItem.builder(ContentType.MOD, id)
                .name(Json.text(metadata, "name").isBlank() ? id : Json.text(metadata, "name"))
                .version(version)
                .loader(Loader.QUILT)
                .description(Json.text(metadata, "description"))
                .authors(new ArrayList<>(metadata.path("contributors").propertyNames()))
                .clientOnly("client".equals(Json.text(root.path("minecraft"), "environment")))
                .depends(dependencies(loader.path("depends")).toArray(Dependency[]::new))
                .breaks(dependencies(loader.path("breaks")).toArray(Dependency[]::new));
        var icon = metadata.path("icon");
        if (icon.isString()) {
            builder.iconPath(icon.asString());
        }
        for (var provided : loader.path("provides")) {
            builder.provides(provided.isString()
                    ? new ProvidedMod(provided.asString(), version)
                    : new ProvidedMod(Json.text(provided, "id"), Json.text(provided, "version").isBlank() ? version : Json.text(provided, "version")));
        }
        return builder;
    }

    private static List<Dependency> dependencies(JsonNode node) {
        var result = new ArrayList<Dependency>();
        for (var dependency : node) {
            if (dependency.isString()) {
                result.add(new Dependency(dependency.asString()));
            } else if (!dependency.path("optional").asBoolean(false)) {
                var versions = dependency.path("versions");
                var ranges = versions.isObject() ? Json.strings(versions.path("any")) : Json.strings(versions);
                result.add(new Dependency(stripNamespace(Json.text(dependency, "id")), ranges));
            }
        }
        return result;
    }

    private static String stripNamespace(String id) {
        var colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }
}

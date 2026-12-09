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
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Reads {@code fabric.mod.json}, including the mods bundled as jar-in-jar. */
public final class FabricModReader implements ContentReader {

    static final String METADATA = "fabric.mod.json";

    @Override
    public Optional<ContentItem.Builder> read(ZipContent zip) {
        return zip.text(METADATA).flatMap(FabricModReader::parse).map(root -> toItem(root, zip));
    }

    private static Optional<JsonNode> parse(String json) {
        try {
            return Optional.of(Json.lenient().readTree(json));
        } catch (JacksonException _) {
            return Optional.empty();
        }
    }

    private static ContentItem.Builder toItem(JsonNode root, ZipContent zip) {
        var id = Json.text(root, "id");
        var version = Json.text(root, "version");
        var builder = ContentItem.builder(ContentType.MOD, id)
                .name(Json.text(root, "name").isBlank() ? id : Json.text(root, "name"))
                .version(version)
                .loader(Loader.FABRIC)
                .description(Json.text(root, "description"))
                .authors(authors(root.path("authors")))
                .clientOnly("client".equals(Json.text(root, "environment")))
                .depends(dependencies(root.path("depends")).toArray(Dependency[]::new))
                .breaks(dependencies(root.path("breaks")).toArray(Dependency[]::new));
        icon(root.path("icon")).ifPresent(builder::iconPath);
        Json.strings(root.path("provides")).forEach(provided -> builder.provides(new ProvidedMod(provided, version)));
        bundled(root, zip).forEach(builder::provides);
        return builder;
    }

    static List<Dependency> dependencies(JsonNode node) {
        var result = new ArrayList<Dependency>();
        if (node.isObject()) {
            node.properties().forEach(entry -> result.add(new Dependency(entry.getKey(), Json.strings(entry.getValue()))));
        }
        return result;
    }

    private static List<String> authors(JsonNode node) {
        var result = new ArrayList<String>();
        node.forEach(author -> result.add(author.isString() ? author.asString() : Json.text(author, "name")));
        return result.stream().filter(name -> !name.isBlank()).toList();
    }

    /** The icon may be a path or a map of size → path; take the biggest. */
    private static Optional<String> icon(JsonNode node) {
        if (node.isString()) {
            return Optional.of(node.asString());
        }
        if (node.isObject()) {
            return node.properties().stream()
                    .max(Comparator.comparingInt(entry -> parseSize(entry.getKey())))
                    .map(entry -> entry.getValue().asString());
        }
        return Optional.empty();
    }

    private static int parseSize(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    private static List<ProvidedMod> bundled(JsonNode root, ZipContent zip) {
        var result = new ArrayList<ProvidedMod>();
        for (var jar : root.path("jars")) {
            var file = Json.text(jar, "file");
            zip.nestedText(file, METADATA).flatMap(FabricModReader::parse).ifPresent(nested -> {
                var version = Json.text(nested, "version");
                result.add(new ProvidedMod(Json.text(nested, "id"), version));
                Json.strings(nested.path("provides")).forEach(id -> result.add(new ProvidedMod(id, version)));
            });
        }
        return result;
    }
}

package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.FormatRange;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.util.Optional;

/** Reads {@code pack.mcmeta} in all its historical shapes. */
public final class ResourcePackReader implements ContentReader {

    @Override
    public Optional<ContentItem.Builder> read(ZipContent zip) {
        return zip.text("pack.mcmeta").map(json -> {
            var builder = ContentItem.builder(ContentType.RESOURCE_PACK, NameGuess.id(zip.fileName()))
                    .name(NameGuess.displayName(zip.fileName()))
                    .version(NameGuess.version(zip.fileName()));
            try {
                var pack = Json.lenient().readTree(json).path("pack");
                builder.description(NameGuess.stripFormatting(flatten(pack.path("description"))));
                formats(pack).ifPresent(builder::packFormats);
            } catch (JacksonException _) {
                // A broken pack.mcmeta still identifies a resource pack.
            }
            if (zip.has("pack.png")) {
                builder.iconPath("pack.png");
            }
            return builder;
        });
    }

    static Optional<FormatRange> formats(JsonNode pack) {
        if (pack.has("min_format") || pack.has("max_format")) {
            var min = major(pack.path("min_format"));
            var max = major(pack.path("max_format"));
            return Optional.of(new FormatRange(min.orElse(max.orElse(0)), max.orElse(min.orElse(0))));
        }
        var supported = pack.path("supported_formats");
        if (supported.isInt()) {
            return Optional.of(FormatRange.single(supported.asInt()));
        }
        if (supported.isArray() && supported.size() == 2) {
            return Optional.of(new FormatRange(supported.get(0).asInt(), supported.get(1).asInt()));
        }
        if (supported.isObject()) {
            return Optional.of(new FormatRange(supported.path("min_inclusive").asInt(), supported.path("max_inclusive").asInt()));
        }
        return pack.path("pack_format").isNumber() ? Optional.of(FormatRange.single(pack.path("pack_format").asInt())) : Optional.empty();
    }

    /** Formats are an int or [major, minor]; compatibility is decided on the major part. */
    private static Optional<Integer> major(JsonNode node) {
        if (node.isNumber()) {
            return Optional.of(node.asInt());
        }
        return node.isArray() && !node.isEmpty() ? Optional.of(node.get(0).asInt()) : Optional.empty();
    }

    /** Descriptions can be plain text or chat components. */
    private static String flatten(JsonNode node) {
        if (node.isString()) {
            return node.asString();
        }
        var text = new StringBuilder();
        if (node.isArray()) {
            node.forEach(part -> text.append(flatten(part)));
        } else if (node.isObject()) {
            text.append(Json.text(node, "text"));
            node.path("extra").forEach(part -> text.append(flatten(part)));
        }
        return text.toString();
    }
}

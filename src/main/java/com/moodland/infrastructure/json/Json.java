package com.moodland.infrastructure.json;

import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/** Shared Jackson configuration. */
public final class Json {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Mod metadata in the wild often has comments, trailing commas or raw tabs. */
    private static final JsonMapper LENIENT = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS, JsonReadFeature.ALLOW_TRAILING_COMMA,
                    JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS, JsonReadFeature.ALLOW_SINGLE_QUOTES)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private Json() {
    }

    public static JsonMapper mapper() {
        return MAPPER;
    }

    public static JsonMapper lenient() {
        return LENIENT;
    }

    /** A string, or every string of an array. */
    public static List<String> strings(JsonNode node) {
        var values = new ArrayList<String>();
        if (node.isString()) {
            values.add(node.asString());
        } else if (node.isArray()) {
            node.forEach(element -> {
                if (element.isString()) {
                    values.add(element.asString());
                }
            });
        }
        return values;
    }

    public static String text(JsonNode node, String field) {
        var value = node.path(field);
        return value.isValueNode() ? value.asString() : "";
    }
}

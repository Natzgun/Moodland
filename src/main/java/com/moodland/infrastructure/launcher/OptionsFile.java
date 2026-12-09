package com.moodland.infrastructure.launcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Minecraft's {@code options.txt}: {@code key:value} lines, order preserved. */
final class OptionsFile {

    private final Map<String, String> values = new LinkedHashMap<>();

    static OptionsFile read(Path file) throws IOException {
        var options = new OptionsFile();
        if (Files.isRegularFile(file)) {
            for (var line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                var colon = line.indexOf(':');
                if (colon > 0) {
                    options.values.put(line.substring(0, colon), line.substring(colon + 1));
                }
            }
        }
        return options;
    }

    OptionsFile set(String key, String value) {
        values.put(key, value);
        return this;
    }

    /** Minecraft lists enabled packs from lowest to highest priority. */
    OptionsFile resourcePacks(List<String> highestPriorityFirst) {
        var packs = new ArrayList<String>();
        packs.add("vanilla");
        highestPriorityFirst.reversed().forEach(file -> packs.add("file/" + file));
        return set("resourcePacks", packs.stream().map(OptionsFile::quote).collect(Collectors.joining(",", "[", "]")))
                .set("incompatibleResourcePacks", "[]");
    }

    void write(Path file) throws IOException {
        var lines = values.entrySet().stream().map(entry -> entry.getKey() + ":" + entry.getValue()).toList();
        Files.createDirectories(file.getParent());
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}

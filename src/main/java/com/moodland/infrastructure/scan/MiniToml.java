package com.moodland.infrastructure.scan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Just enough TOML to read {@code mods.toml}: tables, arrays of tables, strings (basic,
 * literal and multi-line), booleans and numbers.
 */
final class MiniToml {

    /** One table: its header path ("" for the root) and key/value pairs. */
    record Table(String path, Map<String, String> values) {
        String get(String key) {
            return values.getOrDefault(key, "");
        }
    }

    private MiniToml() {
    }

    static List<Table> parse(String content) {
        var tables = new ArrayList<Table>();
        var current = new Table("", new LinkedHashMap<>());
        tables.add(current);
        var lines = content.lines().toList();
        for (int i = 0; i < lines.size(); i++) {
            var line = stripComment(lines.get(i)).strip();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("[")) {
                current = new Table(line.replaceAll("[\\[\\]]", "").strip(), new LinkedHashMap<>());
                tables.add(current);
                continue;
            }
            var equals = line.indexOf('=');
            if (equals < 0) {
                continue;
            }
            var key = line.substring(0, equals).strip().replace("\"", "");
            var raw = line.substring(equals + 1).strip();
            var quote = raw.startsWith("'''") ? "'''" : raw.startsWith("\"\"\"") ? "\"\"\"" : null;
            if (quote != null) {
                var text = new StringBuilder(raw.substring(3));
                while (!text.toString().contains(quote) && i + 1 < lines.size()) {
                    text.append('\n').append(lines.get(++i));
                }
                var value = text.toString();
                var end = value.indexOf(quote);
                current.values().put(key, (end >= 0 ? value.substring(0, end) : value).strip());
            } else {
                current.values().put(key, scalar(raw));
            }
        }
        return tables;
    }

    private static String scalar(String raw) {
        if ((raw.startsWith("\"") || raw.startsWith("'")) && raw.length() >= 2) {
            var quote = raw.charAt(0);
            var end = raw.indexOf(quote, 1);
            return end > 0 ? raw.substring(1, end) : raw.substring(1);
        }
        return raw;
    }

    private static String stripComment(String line) {
        var inString = false;
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            var c = line.charAt(i);
            if (inString && c == quote) {
                inString = false;
            } else if (!inString && (c == '"' || c == '\'')) {
                inString = true;
                quote = c;
            } else if (!inString && c == '#') {
                return line.substring(0, i);
            }
        }
        return line;
    }
}

package com.moodland.ui.support;

import java.util.Locale;

public final class Formats {

    private static final Locale ES = Locale.forLanguageTag("es");

    private Formats() {
    }

    public static String bytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(ES, "%.0f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format(ES, "%.1f MB", bytes / 1024.0 / 1024);
        return String.format(ES, "%.1f GB", bytes / 1024.0 / 1024 / 1024);
    }

    public static String memory(long megabytes) {
        return megabytes >= 1024 ? String.format(ES, "%.1f GB", megabytes / 1024.0) : megabytes + " MB";
    }

    public static String count(long value) {
        if (value >= 1_000_000) return String.format(ES, "%.1f M", value / 1_000_000.0);
        if (value >= 1_000) return String.format(ES, "%.1f k", value / 1_000.0);
        return String.valueOf(value);
    }

    public static String plural(long count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }
}

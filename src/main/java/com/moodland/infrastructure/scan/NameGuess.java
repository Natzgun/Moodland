package com.moodland.infrastructure.scan;

import java.util.regex.Pattern;

/** Extracts human readable names and versions from file names. */
final class NameGuess {

    private static final Pattern DOTTED_VERSION = Pattern.compile("(?<![\\d.])[vr]?(\\d+(?:\\.\\d+)+)");
    private static final Pattern RELEASE_NUMBER = Pattern.compile("(?i)(?:release|version|ver|v|r)\\s*(\\d+)");

    private NameGuess() {
    }

    static String baseName(String fileName) {
        var dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    static String displayName(String fileName) {
        return baseName(fileName).replace('_', ' ').replaceAll("\\s+", " ").strip();
    }

    static String version(String fileName) {
        var base = baseName(fileName);
        var dotted = DOTTED_VERSION.matcher(base);
        if (dotted.find()) {
            return dotted.group(1);
        }
        var release = RELEASE_NUMBER.matcher(base);
        return release.find() ? release.group(1) : "";
    }

    static String id(String fileName) {
        return baseName(fileName).toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
    }

    /** Removes Minecraft formatting codes such as §a. */
    static String stripFormatting(String text) {
        return text.replaceAll("§.", "").strip();
    }
}

package com.moodland.domain.model;

/** Inclusive range of resource pack formats a pack declares support for. */
public record FormatRange(int min, int max) {

    public FormatRange {
        if (min > max) {
            throw new IllegalArgumentException("min > max: " + min + " > " + max);
        }
    }

    public static FormatRange single(int format) {
        return new FormatRange(format, format);
    }

    public boolean contains(int format) {
        return format >= min && format <= max;
    }

    @Override
    public String toString() {
        return min == max ? String.valueOf(min) : min + "–" + max;
    }
}

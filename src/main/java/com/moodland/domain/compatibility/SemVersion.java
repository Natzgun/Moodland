package com.moodland.domain.compatibility;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A lenient semantic version: numeric core, optional pre-release, build metadata ignored.
 * A trailing dash ({@code 26.1-}) stands for the lowest pre-release of that version.
 */
public record SemVersion(List<Integer> core, List<String> preRelease) implements Comparable<SemVersion> {

    public SemVersion {
        core = List.copyOf(core);
        preRelease = List.copyOf(preRelease);
    }

    public static Optional<SemVersion> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        var value = text.strip();
        if (value.startsWith("v")) {
            value = value.substring(1);
        }
        var plus = value.indexOf('+');
        if (plus >= 0) {
            value = value.substring(0, plus);
        }
        var dash = value.indexOf('-');
        var coreText = dash >= 0 ? value.substring(0, dash) : value;
        var preText = dash >= 0 ? value.substring(dash + 1) : null;
        var core = parseCore(coreText);
        if (core.isEmpty()) {
            return Optional.empty();
        }
        var pre = preText == null ? List.<String>of() : Arrays.asList(preText.split("[.-]", -1));
        return Optional.of(new SemVersion(core.get(), pre));
    }

    private static Optional<List<Integer>> parseCore(String text) {
        if (text.isEmpty()) {
            return Optional.empty();
        }
        var parts = new ArrayList<Integer>();
        for (var part : text.split("\\.", -1)) {
            if (part.isEmpty() || !part.chars().allMatch(Character::isDigit) || part.length() > 9) {
                return Optional.empty();
            }
            parts.add(Integer.parseInt(part));
        }
        return Optional.of(parts);
    }

    public int component(int index) {
        return index < core.size() ? core.get(index) : 0;
    }

    public boolean isPreRelease() {
        return !preRelease.isEmpty();
    }

    @Override
    public int compareTo(SemVersion other) {
        var length = Math.max(core.size(), other.core.size());
        for (int i = 0; i < length; i++) {
            var diff = Integer.compare(component(i), other.component(i));
            if (diff != 0) {
                return diff;
            }
        }
        return comparePreRelease(preRelease, other.preRelease);
    }

    private static int comparePreRelease(List<String> left, List<String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return Boolean.compare(left.isEmpty(), right.isEmpty());
        }
        for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
            var diff = compareIdentifier(left.get(i), right.get(i));
            if (diff != 0) {
                return diff;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static int compareIdentifier(String left, String right) {
        var leftNumeric = !left.isEmpty() && left.chars().allMatch(Character::isDigit) && left.length() < 10;
        var rightNumeric = !right.isEmpty() && right.chars().allMatch(Character::isDigit) && right.length() < 10;
        if (leftNumeric && rightNumeric) {
            return Integer.compare(Integer.parseInt(left), Integer.parseInt(right));
        }
        if (leftNumeric != rightNumeric) {
            return leftNumeric ? -1 : 1;
        }
        return left.compareTo(right);
    }
}

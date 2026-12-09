package com.moodland.domain.compatibility;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Evaluates the version ranges used by mod metadata: Fabric/npm style ({@code >=1.2 <2},
 * {@code ~26.1}, {@code ^1.2.0}, {@code 26.1.x}, {@code *}) and Maven style used by
 * Forge/NeoForge ({@code [1.20,1.21)}).
 */
public final class VersionPredicate {

    private static final Pattern MAVEN_RANGE = Pattern.compile("[\\[(][^\\])]*[\\])]");

    private VersionPredicate() {
    }

    /** True when the version satisfies at least one of the ranges (an empty list accepts all). */
    public static boolean matchesAny(Collection<String> ranges, String version) {
        return ranges.isEmpty() || ranges.stream().anyMatch(range -> matches(range, version));
    }

    public static boolean matches(String range, String version) {
        var trimmed = range.strip();
        if (trimmed.startsWith("[") || trimmed.startsWith("(")) {
            return MAVEN_RANGE.matcher(trimmed).results().anyMatch(m -> matchesMaven(m.group(), version));
        }
        return Arrays.stream(trimmed.split("\\|\\|")).anyMatch(alternative -> matchesAll(alternative.strip(), version));
    }

    private static boolean matchesAll(String constraints, String version) {
        if (constraints.isEmpty() || constraints.equals("*")) {
            return true;
        }
        return Arrays.stream(constraints.split("\\s+")).allMatch(constraint -> matchesConstraint(constraint, version));
    }

    private static boolean matchesConstraint(String constraint, String version) {
        var operator = operatorOf(constraint);
        var target = constraint.substring(operator.length()).strip();
        if (target.isEmpty() || target.equals("*")) {
            return true;
        }
        var candidate = SemVersion.parse(version);
        if (candidate.isEmpty()) {
            return target.equals(version.strip());
        }
        if (isWildcard(target)) {
            return matchesWildcard(target, candidate.get());
        }
        var bound = SemVersion.parse(target);
        if (bound.isEmpty()) {
            return target.equals(version.strip());
        }
        return compare(operator, candidate.get(), bound.get());
    }

    private static String operatorOf(String constraint) {
        for (var operator : List.of(">=", "<=", ">", "<", "=", "~", "^")) {
            if (constraint.startsWith(operator)) {
                return operator;
            }
        }
        return "";
    }

    private static boolean compare(String operator, SemVersion candidate, SemVersion bound) {
        var cmp = candidate.compareTo(bound);
        return switch (operator) {
            case ">=" -> cmp >= 0;
            case "<=" -> cmp <= 0;
            case ">" -> cmp > 0;
            case "<" -> cmp < 0;
            case "~" -> cmp >= 0 && candidate.compareTo(tildeUpperBound(bound)) < 0;
            case "^" -> cmp >= 0 && candidate.compareTo(caretUpperBound(bound)) < 0;
            default -> cmp == 0;
        };
    }

    /** {@code ~a.b.c} allows changes in the last-but-one component: upper bound a.(b+1). */
    private static SemVersion tildeUpperBound(SemVersion bound) {
        var core = bound.core().size() >= 2
                ? List.of(bound.component(0), bound.component(1) + 1)
                : List.of(bound.component(0) + 1);
        return lowestPreRelease(core);
    }

    /** {@code ^a.b.c} allows compatible changes: upper bound (a+1), or 0.(b+1) for 0.x. */
    private static SemVersion caretUpperBound(SemVersion bound) {
        var core = bound.component(0) == 0
                ? List.of(0, bound.component(1) + 1)
                : List.of(bound.component(0) + 1);
        return lowestPreRelease(core);
    }

    private static SemVersion lowestPreRelease(List<Integer> core) {
        return new SemVersion(core, List.of(""));
    }

    private static boolean isWildcard(String target) {
        return Arrays.stream(target.split("\\.")).anyMatch(part -> part.equals("x") || part.equals("X") || part.equals("*"));
    }

    private static boolean matchesWildcard(String target, SemVersion candidate) {
        var parts = target.split("\\.");
        for (int i = 0; i < parts.length; i++) {
            var part = parts[i];
            if (part.equals("x") || part.equals("X") || part.equals("*")) {
                return true;
            }
            if (!part.chars().allMatch(Character::isDigit) || Integer.parseInt(part) != candidate.component(i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesMaven(String range, String version) {
        var candidate = SemVersion.parse(version);
        if (candidate.isEmpty()) {
            return false;
        }
        var inclusiveLow = range.startsWith("[");
        var inclusiveHigh = range.endsWith("]");
        var body = range.substring(1, range.length() - 1);
        var bounds = new ArrayList<>(Arrays.asList(body.split(",", -1)));
        if (bounds.size() == 1) {
            return parseBound(bounds.getFirst()).map(exact -> candidate.get().compareTo(exact) == 0).orElse(false);
        }
        var low = parseBound(bounds.getFirst());
        var high = parseBound(bounds.getLast());
        var aboveLow = low.map(l -> {
            var cmp = candidate.get().compareTo(l);
            return inclusiveLow ? cmp >= 0 : cmp > 0;
        }).orElse(true);
        var belowHigh = high.map(h -> {
            var cmp = candidate.get().compareTo(h);
            return inclusiveHigh ? cmp <= 0 : cmp < 0;
        }).orElse(true);
        return aboveLow && belowHigh;
    }

    private static Optional<SemVersion> parseBound(String text) {
        return text.isBlank() ? Optional.empty() : SemVersion.parse(text.strip());
    }
}

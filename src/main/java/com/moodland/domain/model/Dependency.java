package com.moodland.domain.model;

import java.util.List;
import java.util.Objects;

/** A relation to another mod id, constrained by version ranges (any of them may match). */
public record Dependency(String modId, List<String> ranges) {

    public Dependency {
        Objects.requireNonNull(modId, "modId");
        ranges = List.copyOf(ranges);
    }

    public Dependency(String modId, String... ranges) {
        this(modId, List.of(ranges));
    }

    public String describeRange() {
        return ranges.isEmpty() || ranges.equals(List.of("*")) ? "cualquier versión" : String.join(" o ", ranges);
    }
}

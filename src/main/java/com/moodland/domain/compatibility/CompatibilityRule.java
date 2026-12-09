package com.moodland.domain.compatibility;

import com.moodland.domain.model.Issue;

import java.util.List;

/** One independent compatibility check. Add new checks by adding rules (open/closed). */
@FunctionalInterface
public interface CompatibilityRule {
    List<Issue> evaluate(CompatibilityContext context);
}

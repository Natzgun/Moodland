package com.moodland.domain.compatibility;

import com.moodland.domain.compatibility.rules.BreaksRule;
import com.moodland.domain.compatibility.rules.DependencyRule;
import com.moodland.domain.compatibility.rules.DuplicateModRule;
import com.moodland.domain.compatibility.rules.LoaderRule;
import com.moodland.domain.compatibility.rules.OptimizationAdviceRule;
import com.moodland.domain.compatibility.rules.PlatformVersionRule;
import com.moodland.domain.compatibility.rules.PublishedVersionRule;
import com.moodland.domain.compatibility.rules.ResourcePackFormatRule;
import com.moodland.domain.compatibility.rules.ShaderSupportRule;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.GameTarget;
import com.moodland.domain.model.Issue;

import java.util.Comparator;
import java.util.List;

/** Runs every compatibility rule over a selection and returns the findings, most severe first. */
public final class CompatibilityChecker {

    private final List<CompatibilityRule> rules;

    public CompatibilityChecker(List<CompatibilityRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static CompatibilityChecker withDefaultRules() {
        return new CompatibilityChecker(List.of(
                new LoaderRule(),
                new PlatformVersionRule(),
                new DependencyRule(),
                new BreaksRule(),
                new DuplicateModRule(),
                new ShaderSupportRule(),
                new ResourcePackFormatRule(),
                new PublishedVersionRule(),
                new OptimizationAdviceRule()));
    }

    public List<Issue> check(GameTarget target, List<ContentItem> items) {
        var context = new CompatibilityContext(target, items);
        return rules.stream()
                .flatMap(rule -> rule.evaluate(context).stream())
                .sorted(Comparator.comparing(Issue::severity))
                .toList();
    }
}

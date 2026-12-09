package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.Issue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

/** The same mod can only be loaded once. */
public final class DuplicateModRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        return context.mods().stream()
                .collect(Collectors.groupingBy(ContentItem::id, LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .filter(copies -> copies.size() > 1)
                .map(copies -> Issue.error(copies.getFirst().displayName(), "Está %d veces (%s). Deja solo una versión."
                        .formatted(copies.size(), copies.stream().map(ContentItem::fileName).collect(Collectors.joining(", ")))))
                .toList();
    }
}

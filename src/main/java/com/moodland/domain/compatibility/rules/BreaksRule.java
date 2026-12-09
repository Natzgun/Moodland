package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.compatibility.VersionPredicate;
import com.moodland.domain.model.Issue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Reports mods that declare themselves incompatible with another selected mod. */
public final class BreaksRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var issues = new ArrayList<Issue>();
        var reportedPairs = new HashSet<String>();
        for (var mod : context.mods()) {
            for (var incompatible : mod.breaks()) {
                for (var provider : context.providersOf(incompatible.modId())) {
                    var other = provider.owner();
                    if (other == mod || !VersionPredicate.matchesAny(incompatible.ranges(), provider.version())) {
                        continue;
                    }
                    var pair = mod.fileName().compareTo(other.fileName()) < 0
                            ? mod.fileName() + "|" + other.fileName()
                            : other.fileName() + "|" + mod.fileName();
                    if (reportedPairs.add(pair + mod.id() + other.id())) {
                        issues.add(Issue.error(mod.displayName(), "Es incompatible con %s %s."
                                .formatted(other.displayName(), provider.version())));
                    }
                }
            }
        }
        return issues;
    }
}

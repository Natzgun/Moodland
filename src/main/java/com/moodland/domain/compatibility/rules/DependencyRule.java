package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.compatibility.VersionPredicate;
import com.moodland.domain.model.Issue;

import java.util.ArrayList;
import java.util.List;

/** Every required mod must be present, in a compatible version. */
public final class DependencyRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var issues = new ArrayList<Issue>();
        for (var mod : context.mods()) {
            for (var dependency : mod.dependencies()) {
                if (CompatibilityContext.PLATFORM_IDS.contains(dependency.modId())) {
                    continue;
                }
                var providers = context.providersOf(dependency.modId());
                if (providers.isEmpty()) {
                    issues.add(Issue.error(mod.displayName(), "Falta la dependencia '%s' (%s)."
                            .formatted(dependency.modId(), dependency.describeRange())));
                } else if (providers.stream().noneMatch(p -> VersionPredicate.matchesAny(dependency.ranges(), p.version()))) {
                    issues.add(Issue.error(mod.displayName(), "Necesita '%s' %s pero hay la versión %s."
                            .formatted(dependency.modId(), dependency.describeRange(), providers.getFirst().version())));
                }
            }
        }
        return issues;
    }
}

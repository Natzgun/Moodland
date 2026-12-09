package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.compatibility.VersionPredicate;
import com.moodland.domain.model.Issue;

import java.util.ArrayList;
import java.util.List;

/** Checks the Minecraft and loader versions each mod declares it was designed for. */
public final class PlatformVersionRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var issues = new ArrayList<Issue>();
        for (var mod : context.mods()) {
            for (var dependency : mod.dependencies()) {
                var installed = context.platformVersion(dependency.modId());
                if (installed.isBlank() || VersionPredicate.matchesAny(dependency.ranges(), installed)) {
                    continue;
                }
                var component = dependency.modId().equals("minecraft") ? "Minecraft" : "el loader";
                issues.add(Issue.error(mod.displayName(), "Fue diseñado para %s %s y el modpack usa %s."
                        .formatted(component, dependency.describeRange(), installed)));
            }
        }
        return issues;
    }
}

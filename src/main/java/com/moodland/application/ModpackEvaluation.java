package com.moodland.application;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.Issue;
import com.moodland.domain.model.Severity;
import com.moodland.domain.performance.FpsEstimate;

import java.util.List;

/** Compatibility findings plus a performance estimate (null while hardware is unknown). */
public record ModpackEvaluation(List<ContentItem> items, List<Issue> issues, FpsEstimate estimate) {

    public ModpackEvaluation {
        items = List.copyOf(items);
        issues = List.copyOf(issues);
    }

    public long count(Severity severity) {
        return issues.stream().filter(issue -> issue.severity() == severity).count();
    }

    public boolean hasErrors() {
        return count(Severity.ERROR) > 0;
    }
}

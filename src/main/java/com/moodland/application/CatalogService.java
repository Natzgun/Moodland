package com.moodland.application;

import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.GameTarget;
import com.moodland.domain.model.OnlineInfo;
import com.moodland.domain.port.ProjectCatalog;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/** Discover content on Modrinth and install it (with its required dependencies) into the library. */
public final class CatalogService {

    private static final int MAX_INSTALLS = 15;

    public record InstallReport(List<String> installed, List<String> unavailable) {
    }

    private final ProjectCatalog catalog;
    private final LibraryService library;

    public CatalogService(ProjectCatalog catalog, LibraryService library) {
        this.catalog = catalog;
        this.library = library;
    }

    public List<ProjectCatalog.Entry> search(String text, ContentType type, GameTarget target, int offset) {
        return catalog.search(new ProjectCatalog.Query(text == null ? "" : text, type, target, offset, 20));
    }

    public boolean isInLibrary(String projectId) {
        return installedProjects().contains(projectId);
    }

    public InstallReport install(String projectId, ContentType type, GameTarget target) {
        var installedProjects = installedProjects();
        var installed = new ArrayList<String>();
        var unavailable = new ArrayList<String>();
        var queue = new ArrayDeque<String>();
        var seen = new HashSet<String>();
        queue.add(projectId);
        while (!queue.isEmpty() && installed.size() < MAX_INSTALLS) {
            var current = queue.poll();
            if (!seen.add(current) || (!current.equals(projectId) && installedProjects.contains(current))) {
                continue;
            }
            var currentType = current.equals(projectId) ? type : ContentType.MOD;
            var file = catalog.latestFile(current, currentType, target);
            if (file.isEmpty()) {
                unavailable.add(current);
                continue;
            }
            catalog.download(file.get(), library.directory(currentType));
            installed.add(file.get().fileName());
            queue.addAll(file.get().requiredProjects());
        }
        library.refresh(true);
        return new InstallReport(installed, unavailable);
    }

    private java.util.Set<String> installedProjects() {
        return library.items().stream()
                .map(item -> item.onlineInfo().map(OnlineInfo::projectId).orElse(""))
                .filter(id -> !id.isBlank())
                .collect(Collectors.toSet());
    }
}

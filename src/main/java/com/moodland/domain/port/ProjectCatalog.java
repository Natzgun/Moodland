package com.moodland.domain.port;

import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.GameTarget;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Online catalog to discover and download content. */
public interface ProjectCatalog {

    record Query(String text, ContentType type, GameTarget target, int offset, int limit) {
    }

    record Entry(String projectId, String slug, String title, String description, String author, String iconUrl,
                 long downloads, List<String> categories) {
    }

    record RemoteFile(String projectId, String url, String fileName, String sha1, long size, List<String> requiredProjects) {
    }

    List<Entry> search(Query query);

    Optional<RemoteFile> latestFile(String projectId, ContentType type, GameTarget target);

    /** Downloads and verifies the file, returning where it was stored. */
    Path download(RemoteFile file, Path directory);
}

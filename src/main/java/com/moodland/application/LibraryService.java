package com.moodland.application;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.port.ContentLibrary;
import com.moodland.domain.port.MinecraftInstallation;
import com.moodland.domain.port.ProjectLookup;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Use cases around the user's library of mods, resource packs and shaders. */
public final class LibraryService {

    public record ImportReport(List<String> imported, List<String> skipped) {
    }

    private final ContentLibrary library;
    private final ProjectLookup lookup;
    private final MinecraftInstallation minecraft;
    private volatile List<ContentItem> items = List.of();
    private volatile boolean online;

    public LibraryService(ContentLibrary library, ProjectLookup lookup, MinecraftInstallation minecraft) {
        this.library = library;
        this.lookup = lookup;
        this.minecraft = minecraft;
    }

    /** Rescans the folders; with {@code withOnlineInfo} it also asks Modrinth about each file. */
    public synchronized List<ContentItem> refresh(boolean withOnlineInfo) {
        var scanned = library.scan();
        if (withOnlineInfo) {
            try {
                var info = lookup.lookupBySha1(scanned.stream().map(ContentItem::sha1).toList());
                scanned = scanned.stream().map(item -> info.containsKey(item.sha1()) ? item.withOnline(info.get(item.sha1())) : item).toList();
                online = true;
            } catch (RuntimeException _) {
                online = false;
            }
        }
        items = scanned;
        return scanned;
    }

    public List<ContentItem> items() {
        return items;
    }

    public List<ContentItem> items(ContentType type) {
        return items.stream().filter(item -> item.type() == type).toList();
    }

    public Optional<ContentItem> find(ContentType type, String fileName) {
        return items.stream().filter(item -> item.type() == type && item.fileName().equals(fileName)).findFirst();
    }

    /** True when the last refresh could reach the online catalog. */
    public boolean isOnline() {
        return online;
    }

    public Path pathOf(ContentItem item) {
        return library.pathOf(item);
    }

    public Path directory(ContentType type) {
        return library.directory(type);
    }

    public Optional<byte[]> icon(ContentItem item) {
        return library.readIcon(item);
    }

    public ImportReport importFiles(List<Path> files) {
        var imported = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        for (var file : files) {
            var name = file.getFileName().toString();
            try {
                library.importFile(file).ifPresentOrElse(item -> imported.add(item.displayName()),
                        () -> skipped.add(name + " (no es un mod, pack de texturas ni shader)"));
            } catch (UncheckedIOException e) {
                skipped.add(name + " (" + e.getMessage() + ")");
            }
        }
        return new ImportReport(imported, skipped);
    }

    /** Copies everything in the launcher's mods, resourcepacks and shaderpacks folders. */
    public ImportReport importFromMinecraft() {
        var files = new ArrayList<Path>();
        for (var type : ContentType.values()) {
            var folder = minecraft.directory().resolve(type.folderName());
            if (!Files.isDirectory(folder)) {
                continue;
            }
            try (var listing = Files.list(folder)) {
                listing.filter(Files::isRegularFile).forEach(files::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return importFiles(files);
    }

    public void delete(ContentItem item) {
        library.delete(item);
        items = items.stream().filter(existing -> !existing.equals(item)).toList();
    }
}

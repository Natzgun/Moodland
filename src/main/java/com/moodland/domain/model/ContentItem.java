package com.moodland.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A mod, resource pack or shader pack in the user's library, described by the metadata read
 * from its file (and optionally enriched with online information).
 */
public record ContentItem(
        ContentType type,
        String id,
        String name,
        String version,
        Loader loader,
        String description,
        List<String> authors,
        List<Dependency> dependencies,
        List<Dependency> breaks,
        List<ProvidedMod> provides,
        FormatRange packFormats,
        OnlineInfo online,
        String fileName,
        long sizeBytes,
        String sha1,
        String iconPath,
        boolean clientOnly) {

    public ContentItem {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
        authors = List.copyOf(authors);
        dependencies = List.copyOf(dependencies);
        breaks = List.copyOf(breaks);
        provides = List.copyOf(provides);
    }

    public static Builder builder(ContentType type, String id) {
        return new Builder(type, id);
    }

    public Optional<FormatRange> packFormatRange() {
        return Optional.ofNullable(packFormats);
    }

    public Optional<OnlineInfo> onlineInfo() {
        return Optional.ofNullable(online);
    }

    public ContentItem withOnline(OnlineInfo info) {
        return new ContentItem(type, id, name, version, loader, description, authors, dependencies, breaks,
                provides, packFormats, info, fileName, sizeBytes, sha1, iconPath, clientOnly);
    }

    /** Every mod id this file makes available: its own id plus the ones it bundles. */
    public Stream<ProvidedMod> allProvided() {
        return Stream.concat(Stream.of(new ProvidedMod(id, version)), provides.stream()).distinct();
    }

    /** Best human readable description: local metadata first, then online. */
    public String bestDescription() {
        if (description != null && !description.isBlank()) {
            return description;
        }
        return onlineInfo().map(OnlineInfo::description).orElse("");
    }

    public String displayName() {
        return name == null || name.isBlank() ? id : name;
    }

    public static final class Builder {
        private final ContentType type;
        private final String id;
        private String name = "";
        private String version = "";
        private Loader loader = Loader.UNKNOWN;
        private String description = "";
        private final List<String> authors = new ArrayList<>();
        private final List<Dependency> dependencies = new ArrayList<>();
        private final List<Dependency> breaks = new ArrayList<>();
        private final List<ProvidedMod> provides = new ArrayList<>();
        private FormatRange packFormats;
        private OnlineInfo online;
        private String fileName = "";
        private long sizeBytes;
        private String sha1 = "";
        private String iconPath;
        private boolean clientOnly;

        private Builder(ContentType type, String id) {
            this.type = type;
            this.id = id;
        }

        public Builder name(String value) { this.name = value; return this; }
        public Builder version(String value) { this.version = value; return this; }
        public Builder loader(Loader value) { this.loader = value; return this; }
        public Builder description(String value) { this.description = value; return this; }
        public Builder authors(List<String> values) { authors.addAll(values); return this; }
        public Builder depends(Dependency... values) { dependencies.addAll(List.of(values)); return this; }
        public Builder breaks(Dependency... values) { breaks.addAll(List.of(values)); return this; }
        public Builder provides(ProvidedMod... values) { provides.addAll(List.of(values)); return this; }
        public Builder packFormats(FormatRange value) { this.packFormats = value; return this; }
        public Builder online(OnlineInfo value) { this.online = value; return this; }
        public Builder iconPath(String value) { this.iconPath = value; return this; }
        public Builder clientOnly(boolean value) { this.clientOnly = value; return this; }

        public Builder file(String name, long size, String hash) {
            this.fileName = name;
            this.sizeBytes = size;
            this.sha1 = hash;
            return this;
        }

        public ContentItem build() {
            return new ContentItem(type, id, name, version, loader, description, authors, dependencies, breaks,
                    provides, packFormats, online, fileName, sizeBytes, sha1, iconPath, clientOnly);
        }
    }
}

package com.moodland.infrastructure.api;

import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.GameTarget;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.OnlineInfo;
import com.moodland.domain.port.ProjectCatalog;
import com.moodland.domain.port.ProjectLookup;
import com.moodland.infrastructure.cache.DiskCache;
import com.moodland.infrastructure.http.HttpJsonClient;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Modrinth public API v2 (https://docs.modrinth.com) with on-disk caching. */
public final class ModrinthClient implements ProjectLookup, ProjectCatalog {

    private static final String API = "https://api.modrinth.com/v2";
    private static final Duration FOUND_TTL = Duration.ofDays(7);
    private static final Duration MISSING_TTL = Duration.ofDays(1);
    private static final Duration SEARCH_TTL = Duration.ofMinutes(30);
    private static final Duration VERSIONS_TTL = Duration.ofHours(1);
    private static final Duration FOREVER = Duration.ofDays(3650);
    private static final Pattern PROJECT_ID = Pattern.compile("[A-Za-z0-9]{1,32}");
    private static final Pattern SHA1 = Pattern.compile("[0-9a-f]{40}");
    private static final TypeReference<OnlineInfo> INFO = new TypeReference<>() { };
    private static final TypeReference<Boolean> FLAG = new TypeReference<>() { };
    private static final TypeReference<List<Entry>> ENTRIES = new TypeReference<>() { };
    private static final TypeReference<Optional<RemoteFile>> FILE = new TypeReference<>() { };
    private static final int BATCH = 100;

    private final HttpJsonClient http;
    private final DiskCache cache;

    public ModrinthClient(HttpJsonClient http, DiskCache cache) {
        this.http = http;
        this.cache = cache;
    }

    @Override
    public Map<String, OnlineInfo> lookupBySha1(Collection<String> sha1Hashes) {
        var result = new HashMap<String, OnlineInfo>();
        var missing = new ArrayList<String>();
        for (var hash : sha1Hashes.stream().filter(h -> SHA1.matcher(h).matches()).distinct().toList()) {
            var found = cache.getIfFresh("modrinth-file", hash, FOUND_TTL, INFO);
            if (found.isPresent()) {
                result.put(hash, found.get());
            } else if (cache.getIfFresh("modrinth-miss", hash, MISSING_TTL, FLAG).isEmpty()) {
                missing.add(hash);
            }
        }
        for (int start = 0; start < missing.size(); start += BATCH) {
            var batch = missing.subList(start, Math.min(missing.size(), start + BATCH));
            try {
                result.putAll(fetch(batch));
            } catch (RuntimeException offline) {
                batch.forEach(hash -> cache.getIfFresh("modrinth-file", hash, FOREVER, INFO).ifPresent(info -> result.put(hash, info)));
                throw offline;
            }
        }
        return result;
    }

    private Map<String, OnlineInfo> fetch(List<String> hashes) {
        var versions = http.post(URI.create(API + "/version_files"), Map.of("hashes", hashes, "algorithm", "sha1"));
        var projectIds = new ArrayList<String>();
        versions.forEach(version -> projectIds.add(version.path("project_id").asString()));
        var projects = projects(projectIds);
        var result = new HashMap<String, OnlineInfo>();
        for (var hash : hashes) {
            var version = versions.path(hash);
            var project = projects.get(version.path("project_id").asString());
            if (version.isMissingNode() || project == null) {
                cache.put("modrinth-miss", hash, true);
                continue;
            }
            var info = new OnlineInfo(Json.text(project, "id"), Json.text(project, "slug"), Json.text(project, "title"),
                    Json.text(project, "description"), Json.text(project, "icon_url"),
                    Json.strings(version.path("game_versions")), Json.strings(version.path("loaders")),
                    Json.strings(project.path("categories")));
            cache.put("modrinth-file", hash, info);
            result.put(hash, info);
        }
        return result;
    }

    private Map<String, JsonNode> projects(List<String> ids) {
        var valid = ids.stream().filter(id -> PROJECT_ID.matcher(id).matches()).distinct().toList();
        if (valid.isEmpty()) {
            return Map.of();
        }
        var json = Json.mapper().writeValueAsString(valid).replace("\n", "").replace(" ", "");
        var projects = http.get(URI.create(API + "/projects?ids=" + Urls.encode(json)));
        var result = new HashMap<String, JsonNode>();
        projects.forEach(project -> result.put(project.path("id").asString(), project));
        return result;
    }

    @Override
    public List<Entry> search(Query query) {
        var facets = new ArrayList<List<String>>();
        facets.add(List.of("project_type:" + query.type().modrinthType()));
        facets.add(List.of("versions:" + query.target().minecraftVersion()));
        if (query.type() == ContentType.MOD && query.target().loader().supportsMods()) {
            facets.add(query.target().loader().runnableMods().stream().map(l -> "categories:" + l.modrinthId()).toList());
        }
        var url = API + "/search?limit=" + query.limit() + "&offset=" + query.offset()
                + "&index=" + (query.text().isBlank() ? "downloads" : "relevance")
                + "&query=" + Urls.encode(query.text().strip())
                + "&facets=" + Urls.encode(Json.mapper().writeValueAsString(facets).replaceAll("\\s", ""));
        return cache.getOrLoad("modrinth-search", url, SEARCH_TTL, ENTRIES, () -> {
            var entries = new ArrayList<Entry>();
            for (var hit : http.get(URI.create(url)).path("hits")) {
                entries.add(new Entry(Json.text(hit, "project_id"), Json.text(hit, "slug"), Json.text(hit, "title"),
                        Json.text(hit, "description"), Json.text(hit, "author"), Json.text(hit, "icon_url"),
                        hit.path("downloads").asLong(), Json.strings(hit.path("display_categories"))));
            }
            return entries;
        });
    }

    @Override
    public Optional<RemoteFile> latestFile(String projectId, ContentType type, GameTarget target) {
        if (!PROJECT_ID.matcher(projectId).matches()) {
            throw new IllegalArgumentException("Proyecto inválido: " + projectId);
        }
        var loaders = switch (type) {
            case MOD -> target.loader().runnableMods().stream().map(Loader::modrinthId).toList();
            case SHADER -> List.of("iris", "optifine");
            case RESOURCE_PACK -> List.of("minecraft");
        };
        var url = API + "/project/" + projectId + "/version?game_versions="
                + Urls.encode("[\"" + target.minecraftVersion() + "\"]")
                + (loaders.isEmpty() ? "" : "&loaders=" + Urls.encode(Json.mapper().writeValueAsString(loaders).replaceAll("\\s", "")));
        return cache.getOrLoad("modrinth-versions", url, VERSIONS_TTL, FILE, () -> {
            var versions = http.get(URI.create(url));
            if (versions.isEmpty()) {
                return Optional.empty();
            }
            var version = versions.get(0);
            for (var candidate : versions) {
                if ("release".equals(Json.text(candidate, "version_type"))) {
                    version = candidate;
                    break;
                }
            }
            JsonNode chosen = null;
            for (var file : version.path("files")) {
                if (chosen == null || file.path("primary").asBoolean()) {
                    chosen = file;
                }
            }
            if (chosen == null) {
                return Optional.empty();
            }
            var required = new ArrayList<String>();
            for (var dependency : version.path("dependencies")) {
                var id = Json.text(dependency, "project_id");
                if ("required".equals(Json.text(dependency, "dependency_type")) && !id.isBlank()) {
                    required.add(id);
                }
            }
            return Optional.of(new RemoteFile(projectId, Json.text(chosen, "url"), Json.text(chosen, "filename"),
                    chosen.path("hashes").path("sha1").asString(), chosen.path("size").asLong(), required));
        });
    }

    @Override
    public Path download(RemoteFile file, Path directory) {
        var uri = URI.create(file.url());
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !uri.getHost().endsWith("modrinth.com")) {
            throw new IllegalArgumentException("Origen de descarga no permitido: " + uri.getHost());
        }
        var fileName = Path.of(file.fileName()).getFileName().toString();
        if (fileName.isBlank() || fileName.startsWith(".") || !fileName.equals(file.fileName())) {
            throw new IllegalArgumentException("Nombre de archivo inválido: " + file.fileName());
        }
        try {
            Files.createDirectories(directory);
            var temp = Files.createTempFile(directory, ".download-", ".part");
            try {
                String sha1;
                try (var in = new DigestInputStream(http.download(uri), MessageDigest.getInstance("SHA-1"))) {
                    Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
                    sha1 = HexFormat.of().formatHex(in.getMessageDigest().digest());
                }
                if (!file.sha1().isBlank() && !file.sha1().equalsIgnoreCase(sha1)) {
                    throw new IllegalStateException("El archivo descargado está corrupto (SHA-1 no coincide).");
                }
                var target = directory.resolve(fileName);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                return target;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

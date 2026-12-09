package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Loader;
import com.moodland.domain.port.ContentLibrary;
import com.moodland.infrastructure.cache.DiskCache;
import tools.jackson.core.type.TypeReference;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Library stored as {@code mods/}, {@code resourcepacks/} and {@code shaderpacks/} folders.
 * Parsed metadata is cached by file name, size and modification time.
 */
public final class FileSystemContentLibrary implements ContentLibrary {

    private static final Duration SCAN_TTL = Duration.ofDays(30);
    private static final TypeReference<ContentItem> ITEM = new TypeReference<>() {
    };

    private final Path root;
    private final List<ContentReader> readers;
    private final DiskCache cache;

    public FileSystemContentLibrary(Path root, List<ContentReader> readers, DiskCache cache) {
        this.root = root;
        this.readers = List.copyOf(readers);
        this.cache = cache;
    }

    public static FileSystemContentLibrary withDefaultReaders(Path root, DiskCache cache) {
        return new FileSystemContentLibrary(root, List.of(new FabricModReader(), new QuiltModReader(),
                new ForgeModReader(), new ResourcePackReader(), new ShaderPackReader()), cache);
    }

    @Override
    public List<ContentItem> scan() {
        return Arrays.stream(ContentType.values())
                .flatMap(type -> files(type).map(file -> scanFile(type, file)))
                .sorted(Comparator.comparing((ContentItem item) -> item.displayName().toLowerCase(java.util.Locale.ROOT)))
                .toList();
    }

    @Override
    public Path directory(ContentType type) {
        var directory = root.resolve(type.folderName());
        try {
            return Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Path pathOf(ContentItem item) {
        return directory(item.type()).resolve(item.fileName());
    }

    @Override
    public Optional<ContentItem> importFile(Path source) {
        var fileName = source.getFileName().toString();
        var detected = read(source, fileName);
        if (detected.isEmpty()) {
            return Optional.empty();
        }
        var type = detected.get().build().type();
        var target = directory(type).resolve(fileName);
        try {
            if (!Files.exists(target) || !Files.isSameFile(source, target)) {
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo copiar " + fileName, e);
        }
        return Optional.of(scanFile(type, target));
    }

    @Override
    public void delete(ContentItem item) {
        try {
            Files.deleteIfExists(pathOf(item));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<byte[]> readIcon(ContentItem item) {
        if (item.iconPath() == null || item.iconPath().isBlank()) {
            return Optional.empty();
        }
        try (var zip = new ZipFile(pathOf(item).toFile())) {
            return new ZipContent(zip, item.fileName()).bytes(item.iconPath().replaceFirst("^/", ""));
        } catch (IOException | UncheckedIOException _) {
            return Optional.empty();
        }
    }

    private Stream<Path> files(ContentType type) {
        var extension = type == ContentType.MOD ? ".jar" : ".zip";
        try (var listing = Files.list(directory(type))) {
            return listing.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(extension))
                    .toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ContentItem scanFile(ContentType type, Path file) {
        var fileName = file.getFileName().toString();
        try {
            var key = fileName + "|" + Files.size(file) + "|" + Files.getLastModifiedTime(file).toMillis();
            return cache.getOrLoad("scan", key, SCAN_TTL, ITEM, () -> describe(type, file, fileName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ContentItem describe(ContentType type, Path file, String fileName) {
        var builder = read(file, fileName)
                .filter(found -> found.build().type() == type)
                .orElseGet(() -> ContentItem.builder(type, NameGuess.id(fileName))
                        .name(NameGuess.displayName(fileName))
                        .version(NameGuess.version(fileName))
                        .loader(Loader.UNKNOWN));
        try {
            return builder.file(fileName, Files.size(file), sha1(file)).build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Optional<ContentItem.Builder> read(Path file, String fileName) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (var zip = new ZipFile(file.toFile())) {
            var content = new ZipContent(zip, fileName);
            return readers.stream().map(reader -> reader.read(content)).flatMap(Optional::stream).findFirst();
        } catch (ZipException _) {
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String sha1(Path file) throws IOException {
        try (var in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-1"))) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

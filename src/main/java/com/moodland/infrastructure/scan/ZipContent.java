package com.moodland.infrastructure.scan;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/** Read-only view over the entries of a jar/zip. Nothing is ever extracted to disk. */
public final class ZipContent {

    /** Guard against zip bombs when reading metadata entries. */
    private static final int MAX_ENTRY_BYTES = 64 * 1024 * 1024;

    private final ZipFile zip;
    private final String fileName;

    public ZipContent(ZipFile zip, String fileName) {
        this.zip = zip;
        this.fileName = fileName;
    }

    public String fileName() {
        return fileName;
    }

    public boolean has(String entry) {
        return zip.getEntry(entry) != null;
    }

    public List<String> names() {
        return zip.stream().map(ZipEntry::getName).toList();
    }

    public Optional<String> text(String entry) {
        return bytes(entry).map(content -> new String(content, StandardCharsets.UTF_8));
    }

    public Optional<byte[]> bytes(String entry) {
        var found = zip.getEntry(entry);
        if (found == null || found.isDirectory()) {
            return Optional.empty();
        }
        try (var in = zip.getInputStream(found)) {
            return Optional.of(readLimited(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads one entry of a jar nested inside this one (jar-in-jar). */
    public Optional<String> nestedText(String nestedJar, String entry) {
        return bytes(nestedJar).flatMap(content -> {
            try (var nested = new ZipInputStream(new java.io.ByteArrayInputStream(content))) {
                for (var current = nested.getNextEntry(); current != null; current = nested.getNextEntry()) {
                    if (current.getName().equals(entry)) {
                        return Optional.of(new String(readLimited(nested), StandardCharsets.UTF_8));
                    }
                }
                return Optional.<String>empty();
            } catch (IOException _) {
                return Optional.<String>empty();
            }
        });
    }

    private static byte[] readLimited(InputStream in) throws IOException {
        var content = in.readNBytes(MAX_ENTRY_BYTES + 1);
        if (content.length > MAX_ENTRY_BYTES) {
            throw new IOException("Entrada demasiado grande");
        }
        return content;
    }
}

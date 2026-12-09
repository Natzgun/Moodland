package com.moodland.infrastructure;

import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Dependency;
import com.moodland.domain.model.FormatRange;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.ProvidedMod;
import com.moodland.infrastructure.cache.DiskCache;
import com.moodland.infrastructure.scan.FileSystemContentLibrary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileSystemContentLibraryTest {

    @TempDir
    Path temp;
    private FileSystemContentLibrary library;

    @BeforeEach
    void setUp() {
        library = FileSystemContentLibrary.withDefaultReaders(temp.resolve("library"),
                new DiskCache(temp.resolve("cache"), Clock.systemUTC()));
    }

    @Test
    void readsFabricModWithDependenciesAndBundledJars() throws Exception {
        var inner = Zips.create().text("fabric.mod.json", """
                {"id": "fabric-api-base", "version": "2.0.3"}""").toBytes();
        var jar = Zips.create()
                .text("fabric.mod.json", """
                        {
                          "schemaVersion": 1,
                          "id": "iris", "version": "1.10.9+mc26.1.1", "name": "Iris",
                          "description": "Shaders\tmod",
                          "authors": ["coderbot", {"name": "IMS"}],
                          "environment": "client",
                          "icon": {"16": "small.png", "128": "assets/iris/big.png"},
                          "depends": {"fabricloader": ">=0.12.3", "sodium": ["0.8.x"]},
                          "breaks": {"canvas": "*"},
                          "provides": ["oculus"],
                          "jars": [{"file": "META-INF/jars/base.jar"}]
                        }""")
                .bytes("META-INF/jars/base.jar", inner)
                .writeTo(temp.resolve("download/iris.jar"));

        var item = library.importFile(jar).orElseThrow();

        assertEquals(ContentType.MOD, item.type());
        assertEquals(Loader.FABRIC, item.loader());
        assertEquals("Iris", item.name());
        assertTrue(item.clientOnly());
        assertEquals("assets/iris/big.png", item.iconPath());
        assertEquals(List.of("coderbot", "IMS"), item.authors());
        assertTrue(item.dependencies().contains(new Dependency("sodium", "0.8.x")));
        assertTrue(item.breaks().contains(new Dependency("canvas", "*")));
        assertTrue(item.provides().contains(new ProvidedMod("fabric-api-base", "2.0.3")));
        assertTrue(item.provides().contains(new ProvidedMod("oculus", "1.10.9+mc26.1.1")));
        assertEquals(40, item.sha1().length());
        assertTrue(Files.exists(library.directory(ContentType.MOD).resolve("iris.jar")));
    }

    @Test
    void readsNeoForgeToml() throws Exception {
        var jar = Zips.create().text("META-INF/neoforge.mods.toml", """
                modLoader = "javafml"
                loaderVersion = "[4,)"
                logoFile = "logo.png"

                [[mods]]
                modId = "create"
                version = "6.0.4"
                displayName = "Create"
                description = '''
                Building tools
                and aesthetics'''

                [[dependencies.create]]
                    modId = "minecraft"
                    type = "required"
                    versionRange = "[1.21.1,1.21.2)"

                [[dependencies.create]]
                    modId = "flywheel_old"
                    type = "incompatible"
                    versionRange = "[0,1)"
                """).writeTo(temp.resolve("download/create.jar"));

        var item = library.importFile(jar).orElseThrow();

        assertEquals(Loader.NEOFORGE, item.loader());
        assertEquals("create", item.id());
        assertEquals("6.0.4", item.version());
        assertTrue(item.description().contains("and aesthetics"));
        assertTrue(item.dependencies().contains(new Dependency("minecraft", "[1.21.1,1.21.2)")));
        assertTrue(item.breaks().contains(new Dependency("flywheel_old", "[0,1)")));
        assertEquals("logo.png", item.iconPath());
    }

    @Test
    void readsModernResourcePackFormats() throws Exception {
        var zip = Zips.create()
                .text("pack.mcmeta", """
                        {"pack": {"description": {"text": "Faithful", "extra": [{"text": " 64x"}]},
                                  "min_format": 79, "max_format": [100, 0]}}""")
                .bytes("pack.png", new byte[]{1, 2, 3})
                .writeTo(temp.resolve("download/Faithful 64x - Release 13.zip"));

        var item = library.importFile(zip).orElseThrow();

        assertEquals(ContentType.RESOURCE_PACK, item.type());
        assertEquals(new FormatRange(79, 100), item.packFormats());
        assertEquals("Faithful 64x", item.description());
        assertEquals("13", item.version());
        assertArrayEquals(new byte[]{1, 2, 3}, library.readIcon(item).orElseThrow());
    }

    @Test
    void readsLegacySupportedFormats() throws Exception {
        var zip = Zips.create().text("pack.mcmeta", """
                {"pack": {"pack_format": 15, "description": "§aOld pack",
                          "supported_formats": {"min_inclusive": 15, "max_inclusive": 34}}}""")
                .writeTo(temp.resolve("download/old.zip"));

        var item = library.importFile(zip).orElseThrow();

        assertEquals(new FormatRange(15, 34), item.packFormats());
        assertEquals("Old pack", item.description());
    }

    @Test
    void detectsShaderPacks() throws Exception {
        var zip = Zips.create().text("shaders/composite.fsh", "void main() {}")
                .writeTo(temp.resolve("download/Bliss_v2.1.1_(Chocapic13_Shaders_edit).zip"));

        var item = library.importFile(zip).orElseThrow();

        assertEquals(ContentType.SHADER, item.type());
        assertEquals("2.1.1", item.version());
        assertEquals("Bliss v2.1.1 (Chocapic13 Shaders edit)", item.name());
    }

    @Test
    void ignoresFilesThatAreNotMinecraftContent() throws Exception {
        var zip = Zips.create().text("readme.txt", "hello").writeTo(temp.resolve("download/random.zip"));
        var text = Files.writeString(temp.resolve("download/notes.txt"), "not a zip");

        assertTrue(library.importFile(zip).isEmpty());
        assertTrue(library.importFile(text).isEmpty());
    }

    @Test
    void scansEveryFolderOfTheLibrary() throws Exception {
        Zips.create().text("fabric.mod.json", "{\"id\":\"a\",\"version\":\"1\"}")
                .writeTo(library.directory(ContentType.MOD).resolve("a.jar"));
        Zips.create().text("shaders/final.fsh", "")
                .writeTo(library.directory(ContentType.SHADER).resolve("s.zip"));

        var first = library.scan();
        var second = library.scan();

        assertEquals(2, first.size());
        assertEquals(first, second);
    }
}

package com.moodland.application;

import com.moodland.domain.compatibility.CompatibilityChecker;
import com.moodland.domain.model.*;
import com.moodland.domain.performance.FpsEstimator;
import com.moodland.domain.performance.HardwareProfile;
import com.moodland.domain.port.*;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ModpackServiceTest {

    private final List<ContentItem> library = new ArrayList<>();
    private final Map<String, Modpack> saved = new HashMap<>();
    private LauncherInstaller.Bundle exported;

    private final ContentLibrary contentLibrary = new ContentLibrary() {
        @Override public List<ContentItem> scan() { return List.copyOf(library); }
        @Override public Path directory(ContentType type) { return Path.of("/lib", type.folderName()); }
        @Override public Path pathOf(ContentItem item) { return directory(item.type()).resolve(item.fileName()); }
        @Override public Optional<ContentItem> importFile(Path source) { return Optional.empty(); }
        @Override public void delete(ContentItem item) { library.remove(item); }
        @Override public Optional<byte[]> readIcon(ContentItem item) { return Optional.empty(); }
    };

    private final ModpackRepository repository = new ModpackRepository() {
        @Override public List<Modpack> findAll() { return List.copyOf(saved.values()); }
        @Override public void save(Modpack modpack) { saved.put(modpack.id(), modpack); }
        @Override public void delete(String id) { saved.remove(id); }
    };

    private final MinecraftInstallation installation = new MinecraftInstallation() {
        @Override public Path directory() { return Path.of("/mc"); }
        @Override public boolean exists() { return true; }
        @Override public List<String> installedVersions() { return List.of(); }
        @Override public Optional<String> activeProfileName() { return Optional.empty(); }
        @Override public int resourcePackFormat(String version) { return 84; }
    };

    private final LibraryService libraryService = new LibraryService(contentLibrary, hashes -> Map.of(), installation);
    private final ModpackService service = new ModpackService(repository, libraryService, CompatibilityChecker.withDefaultRules(),
            new FpsEstimator(), installation, bundle -> {
                exported = bundle;
                return new LauncherInstaller.Result(Path.of("/mc/instance"), "Moodland · x", "fabric", List.of());
            }, Clock.systemUTC());

    private static ContentItem mod(String id, String file, Dependency... dependencies) {
        return ContentItem.builder(ContentType.MOD, id).name(id).version("1.0").loader(Loader.FABRIC)
                .depends(dependencies).file(file, 1, "").build();
    }

    private Modpack modpack(String... mods) {
        return service.create("Test", "26.1.2", Loader.FABRIC).withMods(List.of(mods));
    }

    @Test
    void addsMissingDependenciesFromTheLibraryTransitively() {
        library.addAll(List.of(
                mod("iris", "iris.jar", new Dependency("sodium", "*")),
                mod("sodium", "sodium.jar", new Dependency("fabric-api", "*")),
                mod("fabric-api", "fabric-api.jar"),
                mod("jei", "jei.jar")));
        libraryService.refresh(false);

        var fixed = service.addMissingDependencies(modpack("iris.jar"));

        assertEquals(Set.of("iris.jar", "sodium.jar", "fabric-api.jar"), Set.copyOf(fixed.mods()));
    }

    @Test
    void reportsFilesThatAreNoLongerInTheLibrary() {
        library.add(mod("jei", "jei.jar"));
        libraryService.refresh(false);
        var hardware = new HardwareProfile("cpu", 8, 16, 4500, 16_000, List.of("RTX 3060"), 1920, 1080);

        var evaluation = service.evaluate(modpack("jei.jar", "gone.jar"), hardware);

        assertTrue(evaluation.issues().stream().anyMatch(issue -> issue.severity() == Severity.ERROR && issue.subject().equals("gone.jar")));
        assertNotNull(evaluation.estimate());
    }

    @Test
    void exportsTheResolvedFilesAndSavesTheModpack() {
        library.add(mod("jei", "jei.jar"));
        libraryService.refresh(false);

        service.export(modpack("jei.jar"));

        assertEquals(List.of(Path.of("/lib/mods/jei.jar")), exported.mods());
        assertEquals(1, saved.size());
    }

    @Test
    void refusesToExportWithMissingFiles() {
        assertThrows(IllegalStateException.class, () -> service.export(modpack("gone.jar")));
    }
}

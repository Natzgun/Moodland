package com.moodland.application;

import com.moodland.domain.compatibility.CompatibilityChecker;
import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.VersionPredicate;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Issue;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.performance.FpsEstimate;
import com.moodland.domain.performance.FpsEstimator;
import com.moodland.domain.performance.HardwareProfile;
import com.moodland.domain.port.LauncherInstaller;
import com.moodland.domain.port.MinecraftInstallation;
import com.moodland.domain.port.ModpackRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Create, evaluate and export modpacks. */
public final class ModpackService {

    private static final int MAX_DEPENDENCY_PASSES = 10;

    private final ModpackRepository repository;
    private final LibraryService library;
    private final CompatibilityChecker checker;
    private final FpsEstimator estimator;
    private final MinecraftInstallation minecraft;
    private final LauncherInstaller installer;
    private final Clock clock;

    public ModpackService(ModpackRepository repository, LibraryService library, CompatibilityChecker checker,
                          FpsEstimator estimator, MinecraftInstallation minecraft, LauncherInstaller installer, Clock clock) {
        this.repository = repository;
        this.library = library;
        this.checker = checker;
        this.estimator = estimator;
        this.minecraft = minecraft;
        this.installer = installer;
        this.clock = clock;
    }

    public List<Modpack> list() {
        return repository.findAll();
    }

    public Modpack create(String name, String minecraftVersion, Loader loader) {
        return Modpack.create(name, minecraftVersion, loader, clock.instant());
    }

    public Modpack save(Modpack modpack) {
        if (modpack.name() == null || modpack.name().isBlank()) {
            throw new IllegalArgumentException("El modpack necesita un nombre.");
        }
        var touched = modpack.touched(clock.instant());
        repository.save(touched);
        return touched;
    }

    public Modpack duplicate(Modpack modpack) {
        return save(modpack.copyAsNew(modpack.name() + " (copia)", clock.instant()));
    }

    public void delete(Modpack modpack) {
        repository.delete(modpack.id());
    }

    public ModpackEvaluation evaluate(Modpack modpack, HardwareProfile hardware) {
        var issues = new ArrayList<Issue>();
        var items = resolve(modpack, issues);
        var target = modpack.target(minecraft.resourcePackFormat(modpack.minecraftVersion()));
        issues.addAll(checker.check(target, items));
        issues.sort(java.util.Comparator.comparing(Issue::severity));
        FpsEstimate estimate = hardware == null ? null : estimator.estimate(hardware, items, modpack.renderDistance());
        return new ModpackEvaluation(items, issues, estimate);
    }

    /** Estimate for any render distance, used to draw the FPS curve. */
    public FpsEstimate estimate(Modpack modpack, HardwareProfile hardware, int renderDistance) {
        return estimator.estimate(hardware, resolve(modpack, new ArrayList<>()), renderDistance);
    }

    /** Adds library mods that satisfy missing dependencies, repeating until nothing changes. */
    public Modpack addMissingDependencies(Modpack modpack) {
        var selected = new LinkedHashSet<>(modpack.mods());
        for (int pass = 0; pass < MAX_DEPENDENCY_PASSES; pass++) {
            var items = selected.stream().map(file -> library.find(ContentType.MOD, file)).flatMap(Optional::stream).toList();
            var context = new CompatibilityContext(modpack.target(0), items);
            var additions = items.stream()
                    .flatMap(item -> item.dependencies().stream())
                    .filter(dependency -> !CompatibilityContext.PLATFORM_IDS.contains(dependency.modId()))
                    .filter(dependency -> !context.isProvided(dependency.modId()))
                    .map(dependency -> library.items(ContentType.MOD).stream()
                            .filter(candidate -> modpack.loader().canRun(candidate.loader()))
                            .filter(candidate -> candidate.allProvided().anyMatch(provided -> provided.id().equals(dependency.modId())
                                    && VersionPredicate.matchesAny(dependency.ranges(), provided.version())))
                            .findFirst())
                    .flatMap(Optional::stream)
                    .map(ContentItem::fileName)
                    .filter(file -> !selected.contains(file))
                    .toList();
            if (additions.isEmpty()) {
                break;
            }
            selected.addAll(additions);
        }
        return modpack.withMods(List.copyOf(selected));
    }

    public LauncherInstaller.Result export(Modpack modpack) {
        var issues = new ArrayList<Issue>();
        var items = resolve(modpack, issues);
        if (!issues.isEmpty()) {
            throw new IllegalStateException(issues.getFirst().message());
        }
        var saved = save(modpack);
        Path shader = items.stream().filter(item -> item.type() == ContentType.SHADER).findFirst().map(library::pathOf).orElse(null);
        var bundle = new LauncherInstaller.Bundle(saved,
                paths(items, ContentType.MOD), paths(items, ContentType.RESOURCE_PACK), shader);
        return installer.install(bundle);
    }

    private List<Path> paths(List<ContentItem> items, ContentType type) {
        return items.stream().filter(item -> item.type() == type).map(library::pathOf).toList();
    }

    /** Library items referenced by the modpack, in modpack order; missing files become errors. */
    private List<ContentItem> resolve(Modpack modpack, List<Issue> issues) {
        var references = Stream.of(
                modpack.mods().stream().map(file -> new Reference(ContentType.MOD, file)),
                modpack.resourcePacks().stream().map(file -> new Reference(ContentType.RESOURCE_PACK, file)),
                Stream.of(modpack.shader()).filter(file -> !file.isBlank()).map(file -> new Reference(ContentType.SHADER, file)))
                .flatMap(stream -> stream).toList();
        var items = new ArrayList<ContentItem>();
        for (var reference : references) {
            library.find(reference.type(), reference.fileName()).ifPresentOrElse(items::add, () ->
                    issues.add(Issue.error(reference.fileName(), "Ya no está en tu biblioteca. Quítalo o vuelve a importarlo.")));
        }
        return items;
    }

    private record Reference(ContentType type, String fileName) {
    }
}

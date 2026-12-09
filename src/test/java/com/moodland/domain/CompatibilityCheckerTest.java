package com.moodland.domain;

import com.moodland.domain.compatibility.CompatibilityChecker;
import com.moodland.domain.model.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CompatibilityCheckerTest {

    private final CompatibilityChecker checker = CompatibilityChecker.withDefaultRules();
    private final GameTarget target = new GameTarget("26.1.2", Loader.FABRIC, "0.19.2", 84);

    private static ContentItem.Builder mod(String id, String version) {
        return ContentItem.builder(ContentType.MOD, id).name(id).version(version).loader(Loader.FABRIC)
                .provides(new ProvidedMod(id, version));
    }

    private List<Issue> errors(ContentItem... items) {
        return checker.check(target, List.of(items)).stream()
                .filter(issue -> issue.severity() == Severity.ERROR).toList();
    }

    @Test
    void acceptsAConsistentSelection() {
        var sodium = mod("sodium", "0.8.9").depends(new Dependency("minecraft", "26.1.x")).build();
        var iris = mod("iris", "1.10.9").depends(new Dependency("sodium", "0.8.x")).build();

        assertTrue(errors(sodium, iris).isEmpty());
    }

    @Test
    void rejectsModBuiltForAnotherGameVersion() {
        var old = mod("old", "1.0").depends(new Dependency("minecraft", "~1.20")).build();

        assertEquals(1, errors(old).size());
    }

    @Test
    void reportsMissingDependency() {
        var iris = mod("iris", "1.10.9").depends(new Dependency("sodium", "0.8.x")).build();

        assertTrue(errors(iris).getFirst().message().contains("sodium"));
    }

    @Test
    void acceptsDependencyBundledInsideAnotherMod() {
        var bundle = mod("journeymap", "6.0").provides(new ProvidedMod("commonnetworking", "1.0.22")).build();
        var consumer = mod("addon", "1").depends(new Dependency("commonnetworking", ">=1.0.17")).build();

        assertTrue(errors(bundle, consumer).isEmpty());
    }

    @Test
    void reportsDeclaredIncompatibility() {
        var sodium = mod("sodium", "0.8.9").breaks(new Dependency("embeddium", "*")).build();
        var embeddium = mod("embeddium", "1.0").build();

        assertEquals(1, errors(sodium, embeddium).size());
    }

    @Test
    void reportsDuplicatedMod() {
        assertEquals(1, errors(mod("jei", "1").build(), mod("jei", "2").build()).size());
    }

    @Test
    void rejectsForgeModOnFabric() {
        var forge = ContentItem.builder(ContentType.MOD, "f").name("f").loader(Loader.FORGE).build();

        assertEquals(1, errors(forge).size());
    }

    @Test
    void rejectsModsOnVanilla() {
        var vanilla = new GameTarget("26.1.2", Loader.VANILLA, "", 84);

        var issues = checker.check(vanilla, List.of(mod("jei", "1").build()));

        assertTrue(issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR));
    }

    @Test
    void requiresAShaderLoaderForShaders() {
        var shader = ContentItem.builder(ContentType.SHADER, "s").name("Bliss").build();

        assertEquals(1, errors(shader).size());
        assertTrue(errors(shader, mod("iris", "1").build()).isEmpty());
    }

    @Test
    void warnsWhenResourcePackFormatDoesNotMatch() {
        var pack = ContentItem.builder(ContentType.RESOURCE_PACK, "p").name("Old")
                .packFormats(new FormatRange(15, 34)).build();

        var issues = checker.check(target, List.of(pack));

        assertEquals(Severity.WARNING, issues.getFirst().severity());
    }

    @Test
    void warnsWhenPublisherDoesNotListTheGameVersion() {
        var online = new OnlineInfo("p", "x", "X", "", "", List.of("1.21"), List.of("fabric"), List.of());
        var item = mod("x", "1").online(online).build();

        var issues = checker.check(target, List.of(item));

        assertEquals(Severity.WARNING, issues.getFirst().severity());
    }

    @Test
    void acceptsResourcePacksPublishedForTheSameVersionFamily() {
        var online = new OnlineInfo("p", "f", "Faithful", "", "", List.of("26.1"), List.of("minecraft"), List.of());
        var pack = ContentItem.builder(ContentType.RESOURCE_PACK, "f").name("Faithful").online(online).build();

        assertTrue(checker.check(target, List.of(pack)).isEmpty());
    }

    @Test
    void onlyHintsWhenAShaderIsNotListedForTheVersion() {
        var online = new OnlineInfo("p", "b", "Bliss", "", "", List.of("1.21.9"), List.of("iris"), List.of());
        var shader = ContentItem.builder(ContentType.SHADER, "b").name("Bliss").online(online).build();

        var issues = checker.check(target, List.of(shader, mod("iris", "1").build()));

        assertTrue(issues.stream().allMatch(issue -> issue.severity() == Severity.INFO));
    }
}

package com.moodland.domain;

import com.moodland.domain.model.*;
import com.moodland.domain.performance.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FpsEstimatorTest {

    private final FpsEstimator estimator = new FpsEstimator();
    private final HardwareProfile laptop = new HardwareProfile("i7-13620H", 10, 16, 4900, 31_000,
            List.of("Intel UHD Graphics", "NVIDIA GeForce RTX 4060 Max-Q / Mobile"), 1920, 1080);
    private final HardwareProfile weak = new HardwareProfile("Celeron", 2, 2, 2000, 4_000,
            List.of("Intel UHD Graphics 600"), 1366, 768);

    private static ContentItem mod(String id) {
        return ContentItem.builder(ContentType.MOD, id).name(id).build();
    }

    private static ContentItem shader(String name) {
        return ContentItem.builder(ContentType.SHADER, name).name(name).build();
    }

    private int fps(HardwareProfile hardware, List<ContentItem> items) {
        return estimator.estimate(hardware, items, 12).averageFps();
    }

    @Test
    void optimizersRaiseFps() {
        assertTrue(fps(laptop, List.of(mod("sodium"))) > fps(laptop, List.of()));
    }

    @Test
    void shadersLowerFps() {
        assertTrue(fps(laptop, List.of(shader("Bliss"))) < fps(laptop, List.of()));
    }

    @Test
    void betterHardwareGivesMoreFps() {
        assertTrue(fps(laptop, List.of()) > 2 * fps(weak, List.of()));
    }

    @Test
    void usesTheStrongestGpu() {
        assertTrue(estimator.estimate(laptop, List.of(), 12).gpuUsed().contains("RTX 4060"));
    }

    @Test
    void recommendsMoreMemoryForMoreModsWithoutExceedingHalfOfTheSystem() {
        var many = new ArrayList<ContentItem>();
        for (int i = 0; i < 200; i++) {
            many.add(mod("m" + i));
        }
        var few = estimator.estimate(laptop, List.of(mod("a")), 12);
        var heavy = estimator.estimate(laptop, many, 12);

        assertTrue(heavy.recommendedMemoryMb() > few.recommendedMemoryMb());
        assertTrue(estimator.estimate(weak, many, 12).recommendedMemoryMb() <= 2048);
    }

    @Test
    void flagsAnUnplayableCombination() {
        var estimate = estimator.estimate(weak, List.of(shader("SEUS PTGI")), 16);

        assertEquals(Verdict.POOR, estimate.verdict());
        assertTrue(estimate.minFps() <= estimate.averageFps() && estimate.averageFps() <= estimate.maxFps());
    }
}

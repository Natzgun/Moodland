package com.moodland.domain.performance;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Estimates average FPS and memory needs of a modpack. Vanilla FPS is derived from CPU and
 * GPU scores; content then scales the CPU-bound part (mods) and the GPU-bound part
 * (shaders, high resolution textures). Numbers are approximations meant to compare setups.
 */
public final class FpsEstimator {

    private static final double GPU_FPS_PER_POINT = 4.0;
    private static final double CPU_FPS_PER_POINT = 3.0;
    private static final double REFERENCE_PIXELS = 1920.0 * 1080.0;
    private static final int REFERENCE_RENDER_DISTANCE = 12;
    /** Below this distance the game is limited by other work, so FPS stops growing. */
    private static final int MIN_EFFECTIVE_DISTANCE = 6;
    private static final double MAX_OPTIMIZER_BOOST = 2.6;
    private static final double MIN_MOD_MULTIPLIER = 0.45;
    private static final int BASE_MEMORY_MB = 2048;
    private static final int MEMORY_PER_MOD_MB = 35;
    private static final int MIN_MEMORY_CAP_MB = 1024;
    private static final int MAX_MEMORY_MB = 16_384;
    private static final int MEMORY_STEP_MB = 256;

    public FpsEstimate estimate(HardwareProfile hardware, List<ContentItem> items, int renderDistance) {
        var notes = new ArrayList<String>();
        var gpu = GpuRating.best(hardware.gpus());
        var cpuScore = CpuRating.score(hardware);

        var resolutionFactor = Math.pow(REFERENCE_PIXELS / hardware.pixels(), 0.6);
        var distanceFactor = Math.pow((double) REFERENCE_RENDER_DISTANCE / Math.max(MIN_EFFECTIVE_DISTANCE, renderDistance), 0.8);
        var gpuFps = gpu.score() * GPU_FPS_PER_POINT * resolutionFactor * distanceFactor;
        var cpuFps = cpuScore * CPU_FPS_PER_POINT * distanceFactor;

        var mods = ofType(items, ContentType.MOD);
        var optimizer = optimizerBoost(mods, notes);
        cpuFps *= optimizer * modsMultiplier(mods, notes);
        gpuFps *= optimizer * shaderMultiplier(items, notes) * texturesMultiplier(items, notes);

        var average = (int) Math.max(1, Math.round(Math.min(gpuFps, cpuFps)));
        var memory = memoryNeeds(hardware, items, renderDistance);
        var verdict = Verdict.forFps(average);
        if (!memory.enough()) {
            verdict = verdict.downgrade();
            notes.add("Memoria justa: el modpack pide ~%d MB y solo conviene asignar %d MB.".formatted(memory.required(), memory.recommended()));
        }
        notes.add(gpuFps < cpuFps ? "Cuello de botella: tarjeta gráfica." : "Cuello de botella: procesador.");
        return new FpsEstimate(average, (int) Math.max(1, Math.round(average * 0.55)), (int) Math.round(average * 1.35),
                verdict, gpu.name(), gpu.score(), cpuScore, memory.recommended(), memory.required(), memory.enough(), notes);
    }

    private static List<ContentItem> ofType(List<ContentItem> items, ContentType type) {
        return items.stream().filter(item -> item.type() == type).toList();
    }

    private static double optimizerBoost(List<ContentItem> mods, List<String> notes) {
        var boost = 1.0;
        for (var mod : mods) {
            var multiplier = ImpactCatalog.optimizerMultiplier(mod);
            if (multiplier.isPresent() && multiplier.get() > 1.0) {
                boost *= multiplier.get();
                notes.add("%s: +%d%% FPS".formatted(mod.displayName(), Math.round((multiplier.get() - 1) * 100)));
            }
        }
        return Math.min(boost, MAX_OPTIMIZER_BOOST);
    }

    private static double modsMultiplier(List<ContentItem> mods, List<String> notes) {
        var multiplier = mods.stream()
                .filter(mod -> ImpactCatalog.optimizerMultiplier(mod).isEmpty())
                .mapToDouble(ImpactCatalog::modMultiplier)
                .reduce(1.0, (a, b) -> a * b);
        multiplier = Math.max(MIN_MOD_MULTIPLIER, multiplier);
        if (multiplier < 0.97) {
            notes.add("Carga de mods: −%d%% FPS".formatted(Math.round((1 - multiplier) * 100)));
        }
        return multiplier;
    }

    /** Only one shader is active at a time; assume the heaviest one selected. */
    private static double shaderMultiplier(List<ContentItem> items, List<String> notes) {
        return ofType(items, ContentType.SHADER).stream()
                .min(Comparator.comparingDouble(ImpactCatalog::shaderMultiplier))
                .map(shader -> {
                    var multiplier = ImpactCatalog.shaderMultiplier(shader);
                    notes.add("Shader %s: −%d%% FPS".formatted(shader.displayName(), Math.round((1 - multiplier) * 100)));
                    return multiplier;
                })
                .orElse(1.0);
    }

    private static double texturesMultiplier(List<ContentItem> items, List<String> notes) {
        var resolution = maxTextureResolution(items);
        var multiplier = switch (resolution) {
            case 16, 32 -> 1.0;
            case 64 -> 0.92;
            case 128 -> 0.82;
            case 256 -> 0.65;
            default -> 0.45;
        };
        if (multiplier < 1.0) {
            notes.add("Texturas %dx: −%d%% FPS".formatted(resolution, Math.round((1 - multiplier) * 100)));
        }
        return multiplier;
    }

    private static int maxTextureResolution(List<ContentItem> items) {
        return ofType(items, ContentType.RESOURCE_PACK).stream().mapToInt(ImpactCatalog::textureResolution).max().orElse(16);
    }

    private record MemoryNeeds(int required, int recommended, boolean enough) {
    }

    private static MemoryNeeds memoryNeeds(HardwareProfile hardware, List<ContentItem> items, int renderDistance) {
        var mods = ofType(items, ContentType.MOD);
        var saving = Math.min(0.25, mods.stream().mapToDouble(ImpactCatalog::memorySaving).sum());
        var textures = switch (maxTextureResolution(items)) {
            case 16, 32 -> 0;
            case 64 -> 512;
            case 128 -> 1024;
            case 256 -> 2048;
            default -> 4096;
        };
        var shader = ofType(items, ContentType.SHADER).isEmpty() ? 0 : 512;
        var distance = Math.max(0, renderDistance - REFERENCE_RENDER_DISTANCE) * 64;
        var required = (int) Math.round((BASE_MEMORY_MB + mods.size() * MEMORY_PER_MOD_MB) * (1 - saving)) + textures + shader + distance;
        var cap = (int) Math.min(MAX_MEMORY_MB, Math.max(MIN_MEMORY_CAP_MB, hardware.totalMemoryMb() / 2));
        var recommended = required <= cap ? roundUp(required) : roundDown(cap);
        return new MemoryNeeds(required, Math.min(recommended, roundDown(Math.max(cap, MEMORY_STEP_MB))), required <= cap);
    }

    private static int roundUp(int value) {
        return (value + MEMORY_STEP_MB - 1) / MEMORY_STEP_MB * MEMORY_STEP_MB;
    }

    private static int roundDown(int value) {
        return value / MEMORY_STEP_MB * MEMORY_STEP_MB;
    }
}

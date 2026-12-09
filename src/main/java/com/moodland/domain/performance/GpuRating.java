package com.moodland.domain.performance;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Heuristic 1–100 score of a graphics card from its marketing name. It is an approximation
 * for Minecraft (an OpenGL game), good enough to compare tiers.
 */
public final class GpuRating {

    private static final Pattern NVIDIA = Pattern.compile("(rtx|gtx|gt)\\s*(\\d{3,4})");
    private static final Pattern RADEON = Pattern.compile("rx\\s*(\\d{3,4})");
    private static final Pattern APPLE = Pattern.compile("apple m(\\d)");
    private static final Map<Integer, Integer> NVIDIA_GENERATION = Map.of(
            50, 72, 40, 62, 30, 54, 20, 45, 16, 36, 10, 32, 9, 22, 7, 14);
    private static final Map<Integer, Integer> RADEON_SERIES = Map.of(9, 66, 7, 56, 6, 48, 5, 38);
    private static final int UNKNOWN = 20;

    private GpuRating() {
    }

    public record RatedGpu(String name, int score) {
    }

    public static RatedGpu best(List<String> gpus) {
        return gpus.stream()
                .map(name -> new RatedGpu(name, score(name)))
                .max(Comparator.comparingInt(RatedGpu::score))
                .orElse(new RatedGpu("GPU desconocida", UNKNOWN));
    }

    public static int score(String gpuName) {
        var name = gpuName.toLowerCase(Locale.ROOT);
        var raw = desktopScore(name);
        var mobile = name.contains("mobile") || name.contains("max-q") || name.contains("laptop");
        var score = mobile && raw > 20 ? raw * 0.85 : raw;
        return (int) Math.max(1, Math.min(100, Math.round(score)));
    }

    private static double desktopScore(String name) {
        if (name.contains("llvmpipe") || name.contains("software") || name.contains("basic render")) {
            return 2;
        }
        var nvidia = NVIDIA.matcher(name);
        if (nvidia.find()) {
            return nvidiaScore(nvidia.group(2), name);
        }
        var radeon = RADEON.matcher(name);
        if (radeon.find()) {
            return radeonScore(radeon.group(1));
        }
        var apple = APPLE.matcher(name);
        if (apple.find()) {
            var base = 22 + Integer.parseInt(apple.group(1)) * 6;
            return base + (name.contains("ultra") ? 34 : name.contains("max") ? 24 : name.contains("pro") ? 12 : 0);
        }
        return integratedScore(name);
    }

    private static double nvidiaScore(String digits, String name) {
        int generation;
        int tier;
        if (digits.length() == 4) {
            generation = Integer.parseInt(digits.substring(0, 2));
            tier = Integer.parseInt(digits.substring(2));
        } else {
            generation = Integer.parseInt(digits.substring(0, 1));
            tier = Integer.parseInt(digits.substring(1));
        }
        var base = NVIDIA_GENERATION.getOrDefault(generation, 15);
        var bonus = tier >= 90 ? 30 : tier >= 80 ? 22 : tier >= 70 ? 16 : tier >= 60 ? 10 : tier >= 50 ? 4 : 0;
        var variant = name.contains(" ti") ? 3 : name.contains("super") ? 2 : 0;
        return base + bonus + variant;
    }

    private static double radeonScore(String digits) {
        if (digits.length() == 3) {
            return 22;
        }
        var series = Character.getNumericValue(digits.charAt(0));
        var tier = Character.getNumericValue(digits.charAt(1));
        return RADEON_SERIES.getOrDefault(series, 30) + tier * 3.5;
    }

    private static double integratedScore(String name) {
        if (name.contains("890m") || name.contains("880m") || name.contains("780m")) return 24;
        if (name.contains("760m") || name.contains("680m")) return 18;
        if (name.contains("b580") || name.contains("b570")) return 50;
        if (name.contains("a770") || name.contains("a750")) return 45;
        if (name.contains("arc")) return 22;
        if (name.contains("iris xe")) return 14;
        if (name.contains("vega") || name.contains("radeon graphics")) return 12;
        if (name.contains("iris")) return 12;
        if (name.contains("uhd")) return 8;
        if (name.contains("hd graphics")) return 5;
        return UNKNOWN;
    }
}

package com.moodland.domain.performance;

/** Minecraft leans on single-thread speed, with some benefit from extra cores (chunk building). */
public final class CpuRating {

    private static final double DEFAULT_GHZ = 3.0;

    private CpuRating() {
    }

    public static int score(HardwareProfile hardware) {
        var ghz = hardware.maxFrequencyMhz() > 0 ? hardware.maxFrequencyMhz() / 1000.0 : DEFAULT_GHZ;
        var cores = Math.max(1, Math.min(hardware.physicalCores(), 8));
        var score = ghz / 5.0 * 80 + cores * 2.5;
        return (int) Math.max(10, Math.min(100, Math.round(score)));
    }
}

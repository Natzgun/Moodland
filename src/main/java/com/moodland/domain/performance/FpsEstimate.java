package com.moodland.domain.performance;

import java.util.List;

/** Result of estimating how a selection will run on a machine. */
public record FpsEstimate(
        int averageFps,
        int minFps,
        int maxFps,
        Verdict verdict,
        String gpuUsed,
        int gpuScore,
        int cpuScore,
        int recommendedMemoryMb,
        int requiredMemoryMb,
        boolean enoughMemory,
        List<String> notes) {

    public FpsEstimate {
        notes = List.copyOf(notes);
    }
}

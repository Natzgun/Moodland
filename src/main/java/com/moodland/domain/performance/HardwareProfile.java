package com.moodland.domain.performance;

import java.util.List;

/** What the machine has, as detected by the system probe. */
public record HardwareProfile(
        String cpuName,
        int physicalCores,
        int logicalCores,
        int maxFrequencyMhz,
        long totalMemoryMb,
        List<String> gpus,
        int screenWidth,
        int screenHeight) {

    public HardwareProfile {
        gpus = List.copyOf(gpus);
    }

    public HardwareProfile withScreen(int width, int height) {
        return new HardwareProfile(cpuName, physicalCores, logicalCores, maxFrequencyMhz, totalMemoryMb, gpus, width, height);
    }

    public long pixels() {
        return screenWidth > 0 && screenHeight > 0 ? (long) screenWidth * screenHeight : 1920L * 1080L;
    }
}

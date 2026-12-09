package com.moodland.infrastructure.system;

import com.moodland.domain.performance.HardwareProfile;
import com.moodland.domain.port.HardwareProbe;
import oshi.SystemInfo;

import java.lang.management.ManagementFactory;
import java.util.List;

/** Detects CPU, memory and GPUs with OSHI, falling back to what the JVM knows. */
public final class OshiHardwareProbe implements HardwareProbe {

    private static final long MB = 1024L * 1024L;

    @Override
    public HardwareProfile detect() {
        try {
            var hardware = new SystemInfo().getHardware();
            var cpu = hardware.getProcessor();
            var gpus = hardware.getGraphicsCards().stream()
                    .map(card -> card.getName().isBlank() ? card.getVendor() : card.getName())
                    .filter(name -> !name.isBlank())
                    .distinct()
                    .toList();
            return new HardwareProfile(cpu.getProcessorIdentifier().getName().strip(), cpu.getPhysicalProcessorCount(),
                    cpu.getLogicalProcessorCount(), (int) (Math.max(0, cpu.getMaxFreq()) / 1_000_000),
                    hardware.getMemory().getTotal() / MB, gpus, 0, 0);
        } catch (RuntimeException | LinkageError _) {
            return fallback();
        }
    }

    private static HardwareProfile fallback() {
        var cores = Runtime.getRuntime().availableProcessors();
        var memory = ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os
                ? os.getTotalMemorySize() / MB
                : Runtime.getRuntime().maxMemory() / MB * 4;
        return new HardwareProfile(System.getProperty("os.arch"), Math.max(1, cores / 2), cores, 0, memory, List.of(), 0, 0);
    }
}

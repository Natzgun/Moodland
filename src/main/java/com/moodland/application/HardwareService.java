package com.moodland.application;

import com.moodland.domain.performance.HardwareProfile;
import com.moodland.domain.port.HardwareProbe;

/** Detects the hardware once and remembers it. */
public final class HardwareService {

    private final HardwareProbe probe;
    private volatile HardwareProfile profile;

    public HardwareService(HardwareProbe probe) {
        this.probe = probe;
    }

    public HardwareProfile detect(int screenWidth, int screenHeight) {
        if (profile == null) {
            profile = probe.detect().withScreen(screenWidth, screenHeight);
        }
        return profile;
    }

    /** Null until {@link #detect} has run. */
    public HardwareProfile current() {
        return profile;
    }
}

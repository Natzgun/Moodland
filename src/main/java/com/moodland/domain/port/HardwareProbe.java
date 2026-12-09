package com.moodland.domain.port;

import com.moodland.domain.performance.HardwareProfile;

public interface HardwareProbe {
    HardwareProfile detect();
}

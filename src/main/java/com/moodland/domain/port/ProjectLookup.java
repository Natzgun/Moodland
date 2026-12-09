package com.moodland.domain.port;

import com.moodland.domain.model.OnlineInfo;

import java.util.Collection;
import java.util.Map;

/** Finds online information for files, identified by their SHA-1. */
public interface ProjectLookup {

    /** Results for the hashes that were found; unknown files are simply absent. */
    Map<String, OnlineInfo> lookupBySha1(Collection<String> sha1Hashes);
}

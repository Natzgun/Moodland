package com.moodland.domain.port;

import com.moodland.domain.model.Modpack;

import java.util.List;

public interface ModpackRepository {

    List<Modpack> findAll();

    void save(Modpack modpack);

    void delete(String modpackId);
}

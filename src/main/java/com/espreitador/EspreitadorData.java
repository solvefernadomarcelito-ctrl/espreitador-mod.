package com.espreitador;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Guarda: se o bau ja foi colocado e em qual noite cada jogador ja recebeu o Espreitador. */
public class EspreitadorData extends SavedData {
    private static final String NAME = "espreitador_data";

    public boolean chestPlaced = false;
    private final Map<UUID, Long> lastNight = new HashMap<>();

    public static EspreitadorData get(ServerLevel level) {
        // sempre usa o armazenamento do Overworld
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(EspreitadorData::load, EspreitadorData::new, NAME);
    }

    public long getLastNight(UUID id) {
        return lastNight.getOrDefault(id, 0L);
    }

    public void setLastNight(UUID id, long night) {
        lastNight.put(id, night);
        setDirty();
    }

    public static EspreitadorData load(CompoundTag tag) {
        EspreitadorData data = new EspreitadorData();
        data.chestPlaced = tag.getBoolean("chestPlaced");
        CompoundTag nights = tag.getCompound("nights");
        for (String key : nights.getAllKeys()) {
            try {
                data.lastNight.put(UUID.fromString(key), nights.getLong(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("chestPlaced", chestPlaced);
        CompoundTag nights = new CompoundTag();
        for (Map.Entry<UUID, Long> e : lastNight.entrySet()) {
            nights.putLong(e.getKey().toString(), e.getValue());
        }
        tag.put("nights", nights);
        return tag;
    }
}

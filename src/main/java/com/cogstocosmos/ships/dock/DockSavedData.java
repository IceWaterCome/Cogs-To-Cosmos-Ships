package com.cogstocosmos.ships.dock;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * The complete ship docks of one dimension, by console position, so they can be listed and flown to without
 * loading chunks. Each console keeps its entry up to date while its chunk is loaded.
 */
public class DockSavedData extends SavedData {
    private static final String NAME = "ctcships_docks";
    private final Map<BlockPos, DockInfo> docks = new HashMap<>();

    public static DockSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(DockSavedData::new, DockSavedData::load), NAME);
    }

    private static DockSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DockSavedData data = new DockSavedData();
        ListTag list = tag.getList("DockList", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            data.docks.put(BlockPos.of(entry.getLong("Pos")), DockInfo.load(entry));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        docks.forEach((pos, info) -> {
            CompoundTag entry = info.save();
            entry.putLong("Pos", pos.asLong());
            list.add(entry);
        });
        tag.put("DockList", list);
        return tag;
    }

    public void put(BlockPos pos, DockInfo info) {
        if (!info.equals(docks.put(pos.immutable(), info))) {
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (docks.remove(pos) != null) {
            setDirty();
        }
    }

    @Nullable
    public DockInfo get(BlockPos pos) {
        return docks.get(pos);
    }

    public Map<BlockPos, DockInfo> all() {
        return docks;
    }
}

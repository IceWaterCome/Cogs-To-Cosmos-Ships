package com.cogstocosmos.ships.dock;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * What the level's dock list knows about one complete dock, so docks can be listed without loading their chunk.
 *
 * @param pad       centre block of the landing pad
 * @param owner     who placed the console; null for docks placed by commands or before owners existed
 * @param ownerName the owner's name when the console was placed, "" if unknown
 * @param open      true = public: everyone may find and use the dock; false = private: only the owner
 * @param name      the console item's custom name, "" if it had none
 */
public record DockInfo(BlockPos pad, @Nullable UUID owner, String ownerName, boolean open, String name) {
    /** Whether a player may find the dock, fly to it and use its console. Ownerless docks are open to all. */
    public boolean usableBy(Player player) {
        return open || owner == null || owner.equals(player.getUUID());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Pad", pad.asLong());
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putBoolean("Public", open);
        tag.putString("Name", name);
        return tag;
    }

    public static DockInfo load(CompoundTag tag) {
        return new DockInfo(BlockPos.of(tag.getLong("Pad")), tag.hasUUID("Owner") ? tag.getUUID("Owner") : null,
                tag.getString("OwnerName"), tag.getBoolean("Public"), tag.getString("Name"));
    }
}

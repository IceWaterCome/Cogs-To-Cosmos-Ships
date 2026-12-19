package com.cogstocosmos.ships.dock;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Checks the pad, keeps the dock in the level's dock list, finds the ship standing on the pad, and remembers who
 * placed the console and whether the dock is public.
 */
public class DockBlockEntity extends BlockEntity {
    /** Nine rows of 5,7,9,9,9,9,9,7,5 plates and four raised guide posts. */
    public static final int PAD_RADIUS = 4;
    public static final int PAD_BLOCKS = 69 + 4;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    /** Public docks can be found and used by everyone; private ones (the default) only by the owner. */
    private boolean open;
    private String customName = "";

    public DockBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.DOCK_BLOCK_ENTITY.get(), pos, state);
    }

    public static BlockPos padCentre(BlockPos console, BlockState state) {
        return console.relative(state.getValue(DockBlock.FACING), PAD_RADIUS + 1);
    }

    public BlockPos padCentre() {
        return padCentre(worldPosition, getBlockState());
    }

    public void setOwner(Player player, String customName) {
        this.owner = player.getUUID();
        this.ownerName = player.getGameProfile().getName();
        this.customName = customName;
        setChanged();
    }

    public DockInfo info() {
        return new DockInfo(padCentre(), owner, ownerName, open, customName);
    }

    public boolean isOwner(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    public String ownerName() {
        return ownerName;
    }

    /** Owner only: switches between public and private. */
    public void toggleOpen(Player player) {
        if (isOwner(player)) {
            open = !open;
            setChanged();
            refresh();
        }
    }

    public int countPlating() {
        if (level == null) {
            return 0;
        }
        BlockPos centre = padCentre();
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-PAD_RADIUS, 0, -PAD_RADIUS),
                centre.offset(PAD_RADIUS, 0, PAD_RADIUS))) {
            int dx = Math.abs(pos.getX() - centre.getX());
            int dz = Math.abs(pos.getZ() - centre.getZ());
            if (dx + dz > 6) {
                continue;
            }
            if (dx == 3 && dz == 3 && level.getBlockState(pos.above()).is(ModRegistries.DOCK_PLATING.get())) {
                count++;
            }
            if (level.getBlockState(pos).is(ModRegistries.DOCK_PLATING.get())) {
                count++;
            }
        }
        return count;
    }

    /** Re-checks the pad, updates the console's look and the level's dock list. Returns whether the dock is complete. */
    public boolean refresh() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return getBlockState().getValue(DockBlock.FORMED);
        }
        boolean formed = countPlating() == PAD_BLOCKS;
        if (getBlockState().getValue(DockBlock.FORMED) != formed) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DockBlock.FORMED, formed));
        }
        DockSavedData data = DockSavedData.get(serverLevel);
        if (formed) {
            data.put(worldPosition, info());
        } else {
            data.remove(worldPosition);
        }
        return formed;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DockBlockEntity dock) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) {
            dock.refresh();
        }
    }

    /** The ship standing on (or hovering just above) the pad; the one closest to the centre if there are several. */
    @Nullable
    public ShipEntity dockedShip() {
        if (level == null) {
            return null;
        }
        BlockPos centre = padCentre();
        AABB area = new AABB(centre.getX() - PAD_RADIUS, centre.getY() + 0.5, centre.getZ() - PAD_RADIUS,
                centre.getX() + PAD_RADIUS + 1, centre.getY() + 4.0, centre.getZ() + PAD_RADIUS + 1);
        Vec3 target = centre.getBottomCenter().add(0, 1, 0);
        return level.getEntitiesOfClass(ShipEntity.class, area, ship -> area.contains(ship.position())
                && Math.abs(ship.getX() - target.x) + Math.abs(ship.getZ() - target.z) <= 7).stream()
                .min(Comparator.comparingDouble(ship -> ship.distanceToSqr(target)))
                .orElse(null);
    }

    public void openMenu(ServerPlayer player) {
        ShipEntity ship = dockedShip();
        // Slot 0: 1 = public; slot 1: 1 = the viewer is the owner (may switch public/private)
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return index == 0 ? (open ? 1 : 0) : (isOwner(player) ? 1 : 0);
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DockMenu.DATA_COUNT;
            }
        };
        player.openMenu(new SimpleMenuProvider(
                        (id, inventory, p) -> new DockMenu(id, inventory, worldPosition, ship, data),
                        Component.translatable("block.ctcships.ship_dock")),
                buf -> {
                    buf.writeBlockPos(worldPosition);
                    buf.writeVarInt(ship == null ? -1 : ship.getId());
                });
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putBoolean("Public", open);
        tag.putString("DockName", customName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        open = tag.getBoolean("Public");
        customName = tag.getString("DockName");
    }
}

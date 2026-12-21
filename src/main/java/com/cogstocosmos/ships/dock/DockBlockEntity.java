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
public class DockBlockEntity extends BlockEntity implements com.cogstocosmos.ships.structure.FusedStructure {
    /** Nine rows of 5,7,9,9,9,9,9,7,5 plates and four raised guide posts. */
    public static final int PAD_RADIUS = 4;
    public static final int PAD_BLOCKS = 69 + 4;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    /** Public docks can be found and used by everyone; private ones (the default) only by the owner. */
    private boolean open;
    private String customName = "";
    private final FormClock formClock = new FormClock();

    /** Client: progress of the forming animation, 0..1; 0 while the dock is incomplete. */
    public float formProgress(float partial) {
        return level == null ? 0 : formClock.progress(level, getBlockState().getValue(DockBlock.FORMED), partial);
    }

    /** Every position of the pad: the octagon on the console's level and the four markers on top of it. */
    public static java.util.List<BlockPos> padBlocks(BlockPos console, BlockState state) {
        BlockPos centre = padCentre(console, state);
        java.util.List<BlockPos> positions = new java.util.ArrayList<>(PAD_BLOCKS);
        for (int dx = -PAD_RADIUS; dx <= PAD_RADIUS; dx++) {
            for (int dz = -PAD_RADIUS; dz <= PAD_RADIUS; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 6) {
                    continue;
                }
                positions.add(centre.offset(dx, 0, dz));
                if (Math.abs(dx) == 3 && Math.abs(dz) == 3) {
                    positions.add(centre.offset(dx, 1, dz));
                }
            }
        }
        return positions;
    }

    @Override
    public void unfuse() {
        restoreParts(getBlockState());
        refresh();
    }

    /** Turns the fused pad back into plating; the state is the console's (it may already be gone from the world). */
    void restoreParts(BlockState console) {
        if (level instanceof ServerLevel serverLevel) {
            com.cogstocosmos.ships.structure.StructurePartBlockEntity.restore(serverLevel, worldPosition,
                    padBlocks(worldPosition, console));
        }
    }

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
        int count = 0;
        for (BlockPos pos : padBlocks(worldPosition, getBlockState())) {
            BlockState state = level.getBlockState(pos);
            // A fused pad: its plates are structure parts of this console
            if (state.is(ModRegistries.DOCK_PLATING.get()) || state.is(ModRegistries.STRUCTURE_PART.get())
                    && com.cogstocosmos.ships.structure.StructurePartBlockEntity.isPartOf(level, pos, worldPosition)) {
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
        if (formed) {
            // Fuses the pad into one structure (a no-op for plates that are parts already)
            com.cogstocosmos.ships.structure.StructurePartBlockEntity.fuse(serverLevel, worldPosition,
                    padBlocks(worldPosition, getBlockState()));
        }
        if (getBlockState().getValue(DockBlock.FORMED) != formed) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DockBlock.FORMED, formed));
            if (formed) {
                BlockPos centre = padCentre();
                serverLevel.playSound(null, centre, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.3F);
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                        centre.getX() + 0.5, centre.getY() + 1.3, centre.getZ() + 0.5, 50, 3.5, 0.3, 3.5, 0.05);
            }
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

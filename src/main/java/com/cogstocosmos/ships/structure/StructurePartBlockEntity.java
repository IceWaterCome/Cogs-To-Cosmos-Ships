package com.cogstocosmos.ships.structure;

import com.cogstocosmos.ships.registry.ModRegistries;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What a structure part replaced, and the console of the structure it belongs to. */
public class StructurePartBlockEntity extends BlockEntity {
    private BlockState original = Blocks.AIR.defaultBlockState();
    @Nullable
    private BlockPos controller;
    /** Set while the structure itself turns this part back into its block: no drop, no further unfusing. */
    boolean restoring;

    public StructurePartBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.STRUCTURE_PART_ENTITY.get(), pos, state);
    }

    public BlockState original() {
        return original;
    }

    @Nullable
    public BlockPos controller() {
        return controller;
    }

    /** True for a part of the structure whose console stands at the given position. */
    public static boolean isPartOf(Level level, BlockPos pos, BlockPos controller) {
        return level.getBlockEntity(pos) instanceof StructurePartBlockEntity part && controller.equals(part.controller);
    }

    /** Replaces the blocks at the given positions with parts of the structure of this console. */
    public static void fuse(ServerLevel level, BlockPos controller, Iterable<BlockPos> positions) {
        BlockState partState = ModRegistries.STRUCTURE_PART.get().defaultBlockState();
        for (BlockPos pos : positions) {
            BlockState state = level.getBlockState(pos);
            if (state.is(partState.getBlock()) || state.isAir()) {
                continue;
            }
            // No neighbour updates: the surroundings must not react to a block that is, to the player, still there
            level.setBlock(pos, partState.setValue(StructurePartBlock.LIT, state.getLightEmission(level, pos) > 0),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (level.getBlockEntity(pos) instanceof StructurePartBlockEntity part) {
                part.original = state;
                part.controller = controller.immutable();
                part.setChanged();
                level.sendBlockUpdated(pos, state, part.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Turns the parts of this console's structure at the given positions back into the blocks they replaced. */
    public static void restore(ServerLevel level, BlockPos controller, Iterable<BlockPos> positions) {
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof StructurePartBlockEntity part && controller.equals(part.controller)) {
                part.restoring = true;
                level.setBlock(pos, part.original, Block.UPDATE_ALL);
            }
        }
    }

    // The client needs the replaced block for pick-block
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Original", NbtUtils.writeBlockState(original));
        if (controller != null) {
            tag.put("Controller", NbtUtils.writeBlockPos(controller));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        original = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Original"));
        controller = NbtUtils.readBlockPos(tag, "Controller").orElse(null);
    }
}

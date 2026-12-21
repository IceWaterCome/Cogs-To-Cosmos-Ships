package com.cogstocosmos.ships.structure;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;

/**
 * Stands in for a block of a finished multiblock (shipyard, ship dock). It is invisible and solid: the structure's
 * console draws the whole structure as one model. It remembers the block it replaced; breaking it drops that block
 * and turns the rest of the structure back into ordinary blocks.
 */
public class StructurePartBlock extends BaseEntityBlock {
    public static final MapCodec<StructurePartBlock> CODEC = simpleCodec(StructurePartBlock::new);
    /** The replaced block gave off light (the shipyard's lamps). */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public StructurePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StructurePartBlockEntity(pos, state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       net.minecraft.world.entity.player.Player player) {
        return level.getBlockEntity(pos) instanceof StructurePartBlockEntity part
                ? new ItemStack(part.original().getBlock()) : ItemStack.EMPTY;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof StructurePartBlockEntity part
                ? List.of(new ItemStack(part.original().getBlock())) : List.of();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState after, boolean moving) {
        if (!state.is(after.getBlock()) && level instanceof ServerLevel
                && level.getBlockEntity(pos) instanceof StructurePartBlockEntity part && !part.restoring
                && part.controller() != null && level.isLoaded(part.controller())
                && level.getBlockEntity(part.controller()) instanceof FusedStructure structure) {
            super.onRemove(state, level, pos, after, moving);
            structure.unfuse();
            return;
        }
        super.onRemove(state, level, pos, after, moving);
    }
}

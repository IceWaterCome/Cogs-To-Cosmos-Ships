package com.cogstocosmos.ships.dock;

import com.cogstocosmos.ships.registry.ModRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The ship dock's console. The pad is a 9x9 octagon with four raised markers of dock plating on the console's level, touching the console
 * with the middle of one edge, on the side the player looked at when placing the console ({@link #FACING}).
 */
public class DockBlock extends BaseEntityBlock {
    public static final MapCodec<DockBlock> CODEC = simpleCodec(DockBlock::new);
    /** Direction from the console to the pad. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** True while the pad is complete; kept up to date by the block entity. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public DockBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DockBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModRegistries.DOCK_BLOCK_ENTITY.get(), DockBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DockBlockEntity dock
                && player instanceof ServerPlayer serverPlayer) {
            if (!dock.info().usableBy(player)) {
                player.displayClientMessage(Component.translatable("message.ctcships.dock.private", dock.ownerName()), true);
            } else if (dock.refresh()) {
                dock.openMenu(serverPlayer);
            } else {
                player.displayClientMessage(Component.translatable("message.ctcships.dock.incomplete",
                        dock.countPlating(), DockBlockEntity.PAD_BLOCKS), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof DockBlockEntity dock) {
            // The player who places the console owns the dock; a renamed console item names it
            Component name = stack.get(DataComponents.CUSTOM_NAME);
            dock.setOwner(player, name == null ? "" : name.getString());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            DockSavedData.get(serverLevel).remove(pos);
            if (level.getBlockEntity(pos) instanceof DockBlockEntity dock) {
                dock.restoreParts(state);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}

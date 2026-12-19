package com.cogstocosmos.ships.item;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** Places a ship; a picked-up ship keeps its cargo and fuel in {@link ModRegistries#SHIP_DATA}. */
public class ShipItem extends Item {
    private final Supplier<EntityType<ShipEntity>> type;

    public ShipItem(Properties properties, Supplier<EntityType<ShipEntity>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        ShipEntity ship = type.get().create(level);
        if (ship == null) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        ship.moveTo(at.x, at.y, at.z, player != null ? player.getYRot() : 0, 0);
        if (!level.noCollision(ship, ship.getBoundingBox())) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel) {
            ItemStack stack = context.getItemInHand();
            CustomData data = stack.get(ModRegistries.SHIP_DATA.get());
            if (data != null) {
                ship.loadShipData(data.copyTag(), level.registryAccess());
            }
            Component name = stack.get(DataComponents.CUSTOM_NAME);
            if (name != null) {
                ship.setCustomName(name);
            }
            // A new ship belongs to whoever places it first; a picked-up ship keeps its owner
            if (player != null && !ship.hasOwner()) {
                ship.setOwner(player);
            }
            level.addFreshEntity(ship);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, at);
            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var model = ModRegistries.modelFor(type.get());
        tooltip.add(Component.translatable("tooltip.ctcships.performance",
                Math.round(model.speedFactor() * 100), model.cargoRows() * 9).withStyle(ChatFormatting.GRAY));
        CustomData data = stack.get(ModRegistries.SHIP_DATA.get());
        if (data != null) {
            CompoundTag tag = data.copyTag();
            int fuel = tag.getCompound("Fuel").getCompound("Fluid").getInt("amount");
            tooltip.add(Component.translatable("tooltip.ctcships.ship.fuel", fuel).withStyle(ChatFormatting.GRAY));
            if (tag.hasUUID("Owner")) {
                tooltip.add(Component.translatable("tooltip.ctcships.ship.owner", tag.getString("OwnerName"))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        tooltip.add(Component.translatable("tooltip.ctcships.ship.pickup").withStyle(ChatFormatting.DARK_GRAY));
    }
}

package com.cogstocosmos.ships.item;

import com.cogstocosmos.ships.dock.DockNavigation;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Remembers one ship dock. Using it lists the docks close by and saves the chosen one on the card; in a ship
 * with a navigation system the card's dock shows up in the dock list (J) from anywhere.
 */
public class CoordinateCardItem extends Item {
    public CoordinateCardItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            DockNavigation.sendCardList(serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CardTarget target = stack.get(ModRegistries.CARD_TARGET.get());
        if (target == null) {
            tooltip.add(Component.translatable("tooltip.ctcships.card.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.literal(target.name()).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.ctcships.card.location",
                    target.console().dimension().location().toString(),
                    target.pad().getX(), target.pad().getY(), target.pad().getZ()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.ctcships.card.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}

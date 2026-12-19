package com.cogstocosmos.ships.item;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A ship upgrade. It does nothing by itself: it is installed into a ship at a ship dock. */
public class UpgradeItem extends Item {
    /** The ship has one slot per kind; the ordinal is the slot index. */
    public enum Kind {
        ANTI_GRAVITY_ENGINE,
        LAUNCH_THRUSTER,
        LIFE_SUPPORT,
        NAVIGATION
    }

    private final Kind kind;
    private final int tier;

    /** @param tier launch thruster tier 1-4 (which planets it reaches); 0 for the other kinds */
    public UpgradeItem(Kind kind, int tier, Properties properties) {
        super(properties.stacksTo(1));
        this.kind = kind;
        this.tier = tier;
    }

    public Kind kind() {
        return kind;
    }

    public int tier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ctcships.upgrade." + kind.name().toLowerCase(Locale.ROOT), tier)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.ctcships.upgrade.install").withStyle(ChatFormatting.DARK_GRAY));
    }
}

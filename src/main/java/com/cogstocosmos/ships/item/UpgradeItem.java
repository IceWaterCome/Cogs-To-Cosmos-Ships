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
        NAVIGATION,
        FUEL_TANK,
        FUEL_EFFICIENCY
    }

    private final Kind kind;
    private final int tier;

    /** @param tier 1-4 for thrusters, tanks and efficiency upgrades, 0 for untiered upgrades */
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
        int value = switch (kind) {
            case FUEL_TANK -> tier * 50;
            case FUEL_EFFICIENCY -> tier * 10;
            default -> tier;
        };
        tooltip.add(Component.translatable("tooltip.ctcships.upgrade." + kind.name().toLowerCase(Locale.ROOT), value)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.ctcships.upgrade.install").withStyle(ChatFormatting.DARK_GRAY));
    }
}

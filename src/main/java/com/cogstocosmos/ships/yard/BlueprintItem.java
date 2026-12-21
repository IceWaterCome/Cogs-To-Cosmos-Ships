package com.cogstocosmos.ships.yard;

import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** The blueprint itself determines the output. Neither the client nor item NBT specifies a result. */
public final class BlueprintItem extends Item {
    /** Every ship takes the same six kinds of parts (ModRegistries.SHIP_PARTS); only the hull panel count differs. */
    public static final int PARTS = 6;
    private static final int WING = 1, ENGINE = 3, HULL_PANEL = 5;
    private final ModRegistries.ShipModel model;

    public BlueprintItem(ModRegistries.ShipModel model) {
        super(new Properties().stacksTo(1));
        this.model = model;
    }

    public ModRegistries.ShipModel model() {
        return model;
    }

    public Item part(int index) {
        return ModRegistries.SHIP_PARTS.get(index).get();
    }

    public int required(int index) {
        return switch (index) {
            case WING, ENGINE -> 2;
            case HULL_PANEL -> switch (model.id()) {
                case "kingfisher" -> 3;
                case "ironwhale" -> 8;
                default -> 4;
            };
            default -> 1;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("yard.ctcships.reusable").withStyle(ChatFormatting.AQUA));
        for (int i = 0; i < PARTS; i++) {
            lines.add(Component.literal(required(i) + " x ").append(part(i).getDescription()).withStyle(ChatFormatting.GRAY));
        }
    }
}

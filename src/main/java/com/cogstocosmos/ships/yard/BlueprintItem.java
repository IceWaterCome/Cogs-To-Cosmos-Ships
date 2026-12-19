package com.cogstocosmos.ships.yard;

import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** The blueprint itself determines the output. Neither the client nor item NBT specifies a result. */
public final class BlueprintItem extends Item {
    private static final String[] COMMON = {"ad_astra:rocket_nose_cone", "ad_astra:rocket_fin",
            "minecraft:glass", "ad_astra:steel_engine", "ad_astra:steel_tank"};
    public static final int PARTS = COMMON.length + 1;
    private final ModRegistries.ShipModel model;

    public BlueprintItem(ModRegistries.ShipModel model) {
        super(new Properties().stacksTo(1));
        this.model = model;
    }

    public ModRegistries.ShipModel model() {
        return model;
    }

    public Item part(int index) {
        if (index < COMMON.length) {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(COMMON[index]));
        }
        return switch (model.id()) {
            case "kingfisher" -> Items.OXIDIZED_COPPER;
            case "ironwhale" -> Items.BARREL;
            default -> Items.COPPER_INGOT;
        };
    }

    public int required(int index) {
        return switch (index) {
            case 1, 3, 5 -> 2;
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

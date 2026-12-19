package com.cogstocosmos.ships;

import com.cogstocosmos.ships.compat.AdAstraTravel;
import com.cogstocosmos.ships.network.ShipActionPayload;
import com.cogstocosmos.ships.registry.ModRegistries;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * A small pilotable spaceship for the Create: Cogs to Cosmos modpack.
 *
 * <p>The ship is an entity ({@link com.cogstocosmos.ships.entity.ShipEntity}): it hovers, flies in six
 * directions without fuel, carries cargo and a fuel tank, and (later phases) flies to Ad Astra planets.
 */
@Mod(CtcShips.MOD_ID)
public final class CtcShips {
    public static final String MOD_ID = "ctcships";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CtcShips(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ShipsConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, HudConfig.SPEC);
        ModRegistries.register(modBus);
        modBus.addListener(ShipActionPayload::register);
        AdAstraTravel.registerLifeSupport();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

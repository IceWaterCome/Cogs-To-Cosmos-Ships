package com.cogstocosmos.ships.compat;

import com.cogstocosmos.ships.entity.ShipEntity;
import earth.terrarium.adastra.api.events.AdAstraEvents;
import earth.terrarium.adastra.api.planets.Planet;
import earth.terrarium.adastra.api.planets.PlanetApi;
import earth.terrarium.adastra.common.config.AdAstraConfig;
import earth.terrarium.adastra.common.menus.base.PlanetsMenuProvider;
import earth.terrarium.adastra.common.planets.AdAstraData;
import earth.terrarium.adastra.common.tags.ModFluidTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/** Everything the ship takes from Ad Astra for travelling between planets, in one place. */
public final class AdAstraTravel {
    /** Height at which rockets, and the ship, leave a planet and pick the destination. */
    public static int atmosphereLeave() {
        return AdAstraConfig.atmosphereLeave;
    }

    /** Fuel a launch costs, in mB: the same as an Ad Astra rocket launch. */
    public static int launchCost(FluidStack fuel) {
        return fuel.is(ModFluidTags.EFFICIENT_FUEL) ? AdAstraConfig.launchEfficientFuelCost : AdAstraConfig.launchFuelCost;
    }

    public static boolean canLaunchFrom(Level level) {
        return AdAstraConfig.launchFromAnywhere || AdAstraData.canLaunchFrom(level.dimension());
    }

    /** Ad Astra's own planet selection screen. Selecting a planet ends in ModUtils.land (see ModUtilsMixin). */
    public static void openPlanetSelection(ServerPlayer player) {
        new PlanetsMenuProvider().openMenu(player);
    }

    public static boolean isDisabled(Planet planet) {
        String id = planet.dimension().location().toString();
        for (String disabled : AdAstraConfig.disabledPlanets.split(",")) {
            if (disabled.equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Gravity of the dimension in m/s^2: the planet's own, 9.807 for dimensions that are not Ad Astra planets. */
    public static float gravity(Level level) {
        Planet planet = PlanetApi.API.getPlanet(level);
        return planet != null ? planet.gravity() : 9.807F;
    }

    /**
     * Life support: people aboard a ship that has it are left alone by Ad Astra's oxygen, temperature and acid
     * rain (a listener that returns false cancels that tick's check).
     */
    public static void registerLifeSupport() {
        AdAstraEvents.OxygenTickEvent.register((level, entity) -> !sheltered(entity));
        AdAstraEvents.TemperatureTickEvent.register((level, entity) -> !sheltered(entity));
        AdAstraEvents.AcidRainTickEvent.register((level, entity) -> !sheltered(entity));
        AdAstraEvents.EntityOxygenEvent.register((entity, hasOxygen) -> hasOxygen || sheltered(entity));
    }

    private static boolean sheltered(Entity entity) {
        return entity.getVehicle() instanceof ShipEntity ship && ship.hasLifeSupport();
    }

    /** Tier a rocket or thruster needs to reach the dimension; 0 if it is not an Ad Astra planet. */
    public static int planetTier(Level level) {
        Planet planet = PlanetApi.API.getPlanet(level);
        return planet != null ? planet.tier() : 0;
    }

    public static boolean isSpace(Level level) {
        return PlanetApi.API.isSpace(level);
    }

    private AdAstraTravel() {
    }
}

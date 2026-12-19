package com.cogstocosmos.ships.mixin.adastra;

import com.cogstocosmos.ships.entity.ShipEntity;
import earth.terrarium.adastra.api.planets.Planet;
import earth.terrarium.adastra.common.menus.PlanetsMenu;
import earth.terrarium.adastra.common.utils.ModUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ad Astra's planet selection only knows its own rockets. These hooks let a pilot of our ship use it:
 * the ship decides whether the trip is allowed, and travels along instead of being swapped for a lander.
 */
@Mixin(value = ModUtils.class, remap = false)
public abstract class ModUtilsMixin {
    @Inject(method = "canTeleportToPlanet", at = @At("HEAD"), cancellable = true)
    private static void ctcships$shipMayTravel(Player player, Planet planet, CallbackInfoReturnable<Boolean> cir) {
        if (player.getVehicle() instanceof ShipEntity ship) {
            cir.setReturnValue(player.containerMenu instanceof PlanetsMenu && ship.canTravelTo(player, planet));
        }
    }

    @Inject(method = "land", at = @At("HEAD"), cancellable = true)
    private static void ctcships$landWithShip(ServerPlayer player, ServerLevel targetLevel, Vec3 pos, CallbackInfo ci) {
        if (player.getVehicle() instanceof ShipEntity ship) {
            ship.travelTo(targetLevel, pos);
            ci.cancel();
        }
    }
}

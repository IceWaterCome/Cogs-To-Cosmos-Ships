package com.cogstocosmos.ships.mixin.adastra;

import com.cogstocosmos.ships.entity.ShipEntity;
import earth.terrarium.adastra.common.menus.PlanetsMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ad Astra's planet selection lists the planets up to the rocket's tier, and gives any other vehicle tier 100.
 * For a ship pilot the tier is the installed launch thruster's. Runs on both sides: the screen filters the list.
 */
@Mixin(value = PlanetsMenu.class, remap = false)
public abstract class PlanetsMenuMixin {
    @Shadow
    @Final
    @Mutable
    protected int tier;

    @Shadow
    @Final
    protected Player player;

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Ljava/util/Set;Ljava/util/Map;Ljava/util/Set;)V",
            at = @At("RETURN"))
    private void ctcships$thrusterTier(CallbackInfo ci) {
        if (player.getVehicle() instanceof ShipEntity ship) {
            tier = ship.thrusterTier();
        }
    }
}

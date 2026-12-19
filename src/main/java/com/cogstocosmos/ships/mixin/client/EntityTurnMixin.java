package com.cogstocosmos.ships.mixin.client;

import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While piloting, the mouse turns the ship about its own axes instead of the player's view. */
@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void ctcships$steerShip(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && player.getVehicle() instanceof ShipEntity ship
                && ship.getControllingPassenger() == player) {
            // Same scale as vanilla's view turning (0.15 degrees per mouse unit)
            ship.turn((float) yRot * 0.15F, (float) xRot * 0.15F);
            ci.cancel();
        }
    }
}

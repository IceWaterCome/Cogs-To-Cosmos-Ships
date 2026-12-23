package com.cogstocosmos.ships.mixin.client;

import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First person in a ship: the pilot sits in the middle of the hull, where the model blocks the view. The camera
 * moves to the ship's cockpit eye point instead, just above the canopy, and turns with the hull.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void ctcships$cockpitView(BlockGetter level, Entity entity, boolean detached, boolean mirrored,
                                      float partialTick, CallbackInfo ci) {
        if (!this.detached && entity != null && entity.getVehicle() instanceof ShipEntity ship) {
            setPosition(ship.cockpitEye(partialTick));
        }
    }
}

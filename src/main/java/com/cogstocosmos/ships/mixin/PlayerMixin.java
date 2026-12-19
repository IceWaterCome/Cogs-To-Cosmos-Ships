package com.cogstocosmos.ships.mixin;

import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In a ship, Shift means "descend": the pilot leaves with the leave key instead. */
@Mixin(Player.class)
public abstract class PlayerMixin extends Entity {
    private PlayerMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void ctcships$stayInShip(CallbackInfoReturnable<Boolean> cir) {
        if (this.getVehicle() instanceof ShipEntity) {
            cir.setReturnValue(false);
        }
    }
}

package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.ShipsConfig;
import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Rushing-air loop for the pilot: louder and higher with speed. Placeholder until the ship has its own sounds. */
public class ShipSoundInstance extends AbstractTickableSoundInstance {
    private final ShipEntity ship;
    private final Player pilot;

    public ShipSoundInstance(ShipEntity ship, Player pilot) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.ship = ship;
        this.pilot = pilot;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.relative = true;
    }

    @Override
    public void tick() {
        if (ship.isRemoved() || pilot.getVehicle() != ship) {
            stop();
            return;
        }
        float share = Mth.clamp(ship.speed(1.0F) / ShipsConfig.FORWARD_SPEED.get().floatValue(), 0, 1);
        volume = 0.05F + share * 0.6F;
        pitch = 0.6F + share * 0.7F;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}

package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.HudConfig;
import com.cogstocosmos.ships.compat.AdAstraTravel;
import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Sample terrain and warnings once per tick. Attitude follows the camera every frame. */
final class FlightInstruments {
    private int entityId = -1;
    private int lastTick = -1;
    private int nextChime;
    private int started;
    private boolean critical;
    float boot, pitch, bank, speed, speedRatio, heading, vertical, fuelRatio;
    int fuel, fuelCapacity;
    double clearance, offset, heightDelta, distance;
    boolean aligned, grounded, landing;
    String warning;
    String state;
    BlockPos dock;

    void reset() {
        entityId = -1;
    }

    void update(ShipEntity ship, float partial) {
        if (ship.getId() != entityId || ship.tickCount < lastTick) {
            entityId = ship.getId();
            started = ship.tickCount;
            nextChime = started;
            lastTick = -1;
            critical = false;
        }
        if (lastTick != ship.tickCount) {
            lastTick = ship.tickCount;
            sample(ship);
        }
        float progress = Mth.clamp((ship.tickCount - started + partial) / 12f, 0, 1);
        boot = 1 - (1 - progress) * (1 - progress);
        Quaternionf orientation = ship.renderOrientation(partial);
        Vector3f nose = orientation.transform(new Vector3f(0, 0, 1));
        pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(nose.y, -1, 1)));
        bank = ShipEntity.rollDegrees(orientation);
        heading = (float) Math.toDegrees(Math.atan2(-nose.x, nose.z)) + 180;
        speed = ship.speed(partial) * 20;
        speedRatio = Mth.clamp(speed / (float) (20 * ship.maxForwardSpeed()), 0, 1);
    }

    private void sample(ShipEntity ship) {
        FluidStack fluid = ship.clientFuel();
        fuel = fluid.getAmount();
        fuelCapacity = Math.max(1, ship.fuelCapacity());
        fuelRatio = Mth.clamp((float) fuel / fuelCapacity, 0, 1);
        vertical = (float) ((ship.getY() - ship.yo) * 20);
        grounded = ship.isGroundedByGravity() && ship.mode() == ShipEntity.MODE_NORMAL;
        dock = ship.dockTarget();
        if (dock != null) {
            offset = Math.hypot(dock.getX() + .5 - ship.getX(), dock.getZ() + .5 - ship.getZ());
            heightDelta = ship.getY() - dock.getY() - 1;
            distance = Math.hypot(offset, heightDelta);
            aligned = offset <= .5;
        } else {
            distance = Double.POSITIVE_INFINITY;
            aligned = false;
        }
        Vec3 start = ship.position().add(0, .05, 0);
        var hit = ship.level().clip(new ClipContext(start, start.add(0, -64.05, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ship));
        clearance = hit.getType() == HitResult.Type.MISS ? Double.NaN :
                Math.max(0, ship.getY() - hit.getLocation().y);
        landing = ship.mode() != ShipEntity.MODE_CLIMB && (distance < 32 || clearance <= 24);
        state = switch (ship.mode()) {
            case ShipEntity.MODE_CLIMB -> "launching";
            case ShipEntity.MODE_DOCK -> "autopilot";
            case ShipEntity.MODE_ENTRY -> "entry";
            case ShipEntity.MODE_ORBIT -> "orbit";
            default -> grounded ? "gravity" : ship.onGround() ? "landed" :
                    ship.isSinking() ? "descending" : ship.speed(1) < .03f ? "hovering" : "flying";
        };

        boolean danger = clearance < 12 && vertical < -10 && !ship.onGround();
        boolean creative = Minecraft.getInstance().player.getAbilities().instabuild;
        boolean noLife = !creative && !ship.hasLifeSupport() && AdAstraTravel.isSpace(ship.level());
        warning = null;
        if (danger) {
            warning = "sink";
        } else if (grounded) {
            warning = "gravity";
        } else if (noLife) {
            warning = "life";
        } else if (clearance < 5 && vertical < -2 && !ship.onGround()) {
            warning = "ground";
        } else if (!creative && ship.mode() == ShipEntity.MODE_NORMAL && (ship.thrusterTier() > 0 || ship.antiGravityOn())) {
            if (ship.thrusterTier() > 0 && fuel < ship.launchCost(fluid)) {
                warning = "launch";
            } else if (fuelRatio < .2f) {
                warning = "low";
            }
        }
        boolean urgent = danger || noLife;
        if (urgent && !critical && ship.tickCount >= nextChime && HudConfig.SOUNDS.get()) {
            Minecraft.getInstance().player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), .28f, .8f);
            nextChime = ship.tickCount + 80;
        }
        critical = urgent;
    }

    boolean critical() {
        return critical;
    }
}

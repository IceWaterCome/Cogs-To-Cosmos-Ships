package com.cogstocosmos.ships.network;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.entity.ShipEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Quaternionf;

/** The pilot's client reports the ship's orientation every tick (position goes through vanilla). */
public record ShipOrientationPayload(Quaternionf orientation) implements CustomPacketPayload {
    public static final Type<ShipOrientationPayload> TYPE = new Type<>(CtcShips.id("ship_orientation"));
    public static final StreamCodec<ByteBuf, ShipOrientationPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.QUATERNIONF, ShipOrientationPayload::orientation, ShipOrientationPayload::new);

    @Override
    public Type<ShipOrientationPayload> type() {
        return TYPE;
    }

    static void handle(ShipOrientationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof ShipEntity ship
                    && ship.getControllingPassenger() == player) {
                ship.setOrientationFromPilot(payload.orientation);
            }
        });
    }
}

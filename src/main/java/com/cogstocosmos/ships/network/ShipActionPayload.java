package com.cogstocosmos.ships.network;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.entity.ShipEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A key the pilot pressed that the server has to act on. */
public record ShipActionPayload(int action) implements CustomPacketPayload {
    public static final int LEAVE = 0;
    public static final int OPEN_INVENTORY = 1;
    public static final int TRAVEL = 2;
    public static final int ENTRY_DONE = 3;
    public static final int FIND_DOCK = 4;
    /** The dock autopilot was switched off by the pilot. */
    public static final int DOCK_ABORT = 5;
    /** The dock autopilot gave up: something is in the way. */
    public static final int DOCK_BLOCKED = 6;
    public static final int TOGGLE_GRAVITY = 7;

    public static final Type<ShipActionPayload> TYPE = new Type<>(CtcShips.id("ship_action"));
    public static final StreamCodec<ByteBuf, ShipActionPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ShipActionPayload::action, ShipActionPayload::new);

    @Override
    public Type<ShipActionPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, STREAM_CODEC, ShipActionPayload::handle)
                .playToServer(ShipOrientationPayload.TYPE, ShipOrientationPayload.STREAM_CODEC, ShipOrientationPayload::handle)
                .playToServer(DockSelectPayload.TYPE, DockSelectPayload.STREAM_CODEC, DockSelectPayload::handle)
                .playToClient(DockListPayload.TYPE, DockListPayload.STREAM_CODEC, DockListPayload::handle);
    }

    private static void handle(ShipActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.getVehicle() instanceof ShipEntity ship)) {
                return;
            }
            switch (payload.action) {
                case LEAVE -> ship.leave(player);
                case OPEN_INVENTORY -> ship.openMenu(player);
                case TOGGLE_GRAVITY -> ship.toggleAntiGravity(player);
                case TRAVEL -> {
                    if (ship.getControllingPassenger() == player) {
                        ship.requestTravel(player);
                    }
                }
                case ENTRY_DONE -> {
                    if (ship.getControllingPassenger() == player) {
                        ship.finishEntry();
                    }
                }
                case FIND_DOCK -> {
                    if (ship.getControllingPassenger() == player) {
                        com.cogstocosmos.ships.dock.DockNavigation.sendFlyList(player, ship);
                    }
                }
                case DOCK_ABORT, DOCK_BLOCKED -> {
                    if (ship.getControllingPassenger() == player) {
                        ship.abortDockFlight(player, payload.action == DOCK_BLOCKED);
                    }
                }
                default -> {
                }
            }
        });
    }
}

package com.cogstocosmos.ships.network;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.dock.DockNavigation;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the dock chosen in the dock selection screen. The server checks the choice again. */
public record DockSelectPayload(int purpose, GlobalPos console) implements CustomPacketPayload {
    public static final Type<DockSelectPayload> TYPE = new Type<>(CtcShips.id("dock_select"));
    public static final StreamCodec<ByteBuf, DockSelectPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DockSelectPayload::purpose,
            GlobalPos.STREAM_CODEC, DockSelectPayload::console,
            DockSelectPayload::new);

    @Override
    public Type<DockSelectPayload> type() {
        return TYPE;
    }

    static void handle(DockSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                DockNavigation.handleSelection(player, payload);
            }
        });
    }
}

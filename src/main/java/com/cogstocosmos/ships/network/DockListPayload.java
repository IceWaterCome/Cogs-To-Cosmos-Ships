package com.cogstocosmos.ships.network;

import com.cogstocosmos.ships.CtcShips;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the docks the player can choose from, which opens the dock selection screen.
 *
 * @param purpose {@link #FLY} or {@link #SAVE_TO_CARD}; sent back with the choice
 */
public record DockListPayload(int purpose, List<DockEntry> docks) implements CustomPacketPayload {
    /** Chosen from a ship: fly there. */
    public static final int FLY = 0;
    /** Chosen with a coordinate card in the hand: save the dock on the card. */
    public static final int SAVE_TO_CARD = 1;

    public static final Type<DockListPayload> TYPE = new Type<>(CtcShips.id("dock_list"));
    public static final StreamCodec<ByteBuf, DockListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DockListPayload::purpose,
            DockEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), DockListPayload::docks,
            DockListPayload::new);

    /** Set by the client setup; a no-op on a dedicated server. */
    public static Consumer<DockListPayload> clientHandler = payload -> {
    };

    @Override
    public Type<DockListPayload> type() {
        return TYPE;
    }

    static void handle(DockListPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}

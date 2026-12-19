package com.cogstocosmos.ships.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One line of a dock list sent to a client.
 *
 * @param console   dimension and console position: what the client sends back when the line is chosen
 * @param pad       centre block of the landing pad
 * @param name      the dock's custom name, "" if it has none
 * @param owner     the owner's name, "" if unknown
 * @param distance  horizontal blocks from the player, -1 if the dock is in another dimension
 * @param fromCard  true if the line comes from a coordinate card in the ship rather than from the scan
 * @param available false if the card's dock is gone or is private now: shown, but cannot be chosen
 */
public record DockEntry(GlobalPos console, BlockPos pad, String name, String owner, int distance,
                        boolean fromCard, boolean available) {
    public static final StreamCodec<ByteBuf, DockEntry> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DockEntry decode(ByteBuf buf) {
            return new DockEntry(GlobalPos.STREAM_CODEC.decode(buf), BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf) - 1, buf.readBoolean(), buf.readBoolean());
        }

        @Override
        public void encode(ByteBuf buf, DockEntry entry) {
            GlobalPos.STREAM_CODEC.encode(buf, entry.console);
            BlockPos.STREAM_CODEC.encode(buf, entry.pad);
            ByteBufCodecs.STRING_UTF8.encode(buf, entry.name);
            ByteBufCodecs.STRING_UTF8.encode(buf, entry.owner);
            ByteBufCodecs.VAR_INT.encode(buf, entry.distance + 1);
            buf.writeBoolean(entry.fromCard);
            buf.writeBoolean(entry.available);
        }
    };
}

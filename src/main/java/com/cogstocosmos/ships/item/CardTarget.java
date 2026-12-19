package com.cogstocosmos.ships.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The dock a coordinate card points to.
 *
 * @param console dimension and position of the dock's console (the dock's identity)
 * @param pad     centre block of its landing pad
 * @param name    the dock's display name when the card was written
 */
public record CardTarget(GlobalPos console, BlockPos pad, String name) {
    public static final Codec<CardTarget> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("console").forGetter(CardTarget::console),
            BlockPos.CODEC.fieldOf("pad").forGetter(CardTarget::pad),
            Codec.STRING.fieldOf("name").forGetter(CardTarget::name)
    ).apply(i, CardTarget::new));

    public static final StreamCodec<ByteBuf, CardTarget> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, CardTarget::console,
            BlockPos.STREAM_CODEC, CardTarget::pad,
            ByteBufCodecs.STRING_UTF8, CardTarget::name,
            CardTarget::new);
}

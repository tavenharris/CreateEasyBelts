package com.example.createeasybelts.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;

/**
 * Stores the player's pending Easy Belt start position and horizontal look direction
 * between the first and second right-click.
 */
public record EasyBeltSelection(BlockPos startPos, Direction preferredDir) {

    public static final StreamCodec<ByteBuf, EasyBeltSelection> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, EasyBeltSelection::startPos,
            Direction.STREAM_CODEC, EasyBeltSelection::preferredDir,
            EasyBeltSelection::new
    );
}

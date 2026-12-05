package com.example.createeasybelts.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Stores the player's pending two-click start position, tool mode,
 * and horizontal look direction between the first and second right-click.
 */
public record EasyBeltSelection(ToolMode mode, BlockPos startPos, Direction preferredDir) {

    public enum ToolMode {
        BELT,
        CHUTE;

        public static final StreamCodec<ByteBuf, ToolMode> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[i], Enum::ordinal);
    }

    public static final StreamCodec<ByteBuf, EasyBeltSelection> STREAM_CODEC = StreamCodec.composite(
            ToolMode.STREAM_CODEC, EasyBeltSelection::mode,
            BlockPos.STREAM_CODEC, EasyBeltSelection::startPos,
            Direction.STREAM_CODEC, EasyBeltSelection::preferredDir,
            EasyBeltSelection::new
    );
}

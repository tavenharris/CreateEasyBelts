package com.example.createeasybuilding.data;

import com.example.createeasybuilding.belt.FunnelHelper;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * Stores the player's pending two-click start position, tool mode,
 * facing/clicked face, palette seed, and optional start funnel placement.
 */
public record EasyBeltSelection(
        ToolMode mode,
        BlockPos startPos,
        Direction preferredDir,
        Direction clickedFace,
        long paletteSeed,
        Optional<FunnelHelper.FunnelPlacement> startFunnel
) {

    public enum ToolMode {
        BELT,
        CHUTE,
        PIPE,
        ZOOP;

        public static final StreamCodec<ByteBuf, ToolMode> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[i], Enum::ordinal);
    }

    private static final StreamCodec<ByteBuf, FunnelHelper.FunnelPlacement> FUNNEL_STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, FunnelHelper.FunnelPlacement::funnelPos,
                    Direction.STREAM_CODEC, FunnelHelper.FunnelPlacement::facing,
                    ByteBufCodecs.BOOL, FunnelHelper.FunnelPlacement::extracting,
                    ByteBufCodecs.BOOL, FunnelHelper.FunnelPlacement::beltFunnel,
                    BlockPos.STREAM_CODEC, FunnelHelper.FunnelPlacement::beltEndpointPos,
                    FunnelHelper.FunnelPlacement::new
            );

    public static final StreamCodec<ByteBuf, EasyBeltSelection> STREAM_CODEC = StreamCodec.composite(
            ToolMode.STREAM_CODEC, EasyBeltSelection::mode,
            BlockPos.STREAM_CODEC, EasyBeltSelection::startPos,
            Direction.STREAM_CODEC, EasyBeltSelection::preferredDir,
            Direction.STREAM_CODEC, EasyBeltSelection::clickedFace,
            ByteBufCodecs.VAR_LONG, EasyBeltSelection::paletteSeed,
            ByteBufCodecs.optional(FUNNEL_STREAM_CODEC), EasyBeltSelection::startFunnel,
            EasyBeltSelection::new
    );
}

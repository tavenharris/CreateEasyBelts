package com.example.createeasybuilding.network;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.data.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serverbound packet sent when the player toggles Palette Zoop mode.
 */
public record TogglePalettePayload(boolean enabled) implements CustomPacketPayload {

    public static final Type<TogglePalettePayload> TYPE =
            new Type<>(CreateEasyBuilding.asResource("toggle_palette"));

    public static final StreamCodec<ByteBuf, TogglePalettePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            TogglePalettePayload::enabled,
            TogglePalettePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendToServer(boolean enabled) {
        PacketDistributor.sendToServer(new TogglePalettePayload(enabled));
    }

    public static void handleServer(TogglePalettePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            ModAttachments.setPaletteZoopEnabled(serverPlayer, payload.enabled());
            Component msg = payload.enabled()
                    ? Component.literal("Palette Zoop (Slots 1-8): ON").withStyle(ChatFormatting.GOLD)
                    : Component.literal("Palette Zoop: OFF (Single Block)").withStyle(ChatFormatting.GRAY);
            serverPlayer.displayClientMessage(msg, true);
        });
    }
}

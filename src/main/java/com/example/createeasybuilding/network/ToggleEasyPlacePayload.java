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

import java.util.Optional;

/**
 * Serverbound packet sent when the player presses the Easy Placing toggle keybind.
 */
public record ToggleEasyPlacePayload(boolean enabled) implements CustomPacketPayload {

    public static final Type<ToggleEasyPlacePayload> TYPE =
            new Type<>(CreateEasyBuilding.asResource("toggle_easy_place"));

    public static final StreamCodec<ByteBuf, ToggleEasyPlacePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            ToggleEasyPlacePayload::enabled,
            ToggleEasyPlacePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendToServer(boolean enabled) {
        PacketDistributor.sendToServer(new ToggleEasyPlacePayload(enabled));
    }

    public static void handleServer(ToggleEasyPlacePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            ModAttachments.setEasyPlaceEnabled(serverPlayer, payload.enabled());
            if (!payload.enabled()) {
                ModAttachments.setSelection(serverPlayer, Optional.empty());
                SyncSelectionPayload.send(serverPlayer, Optional.empty());
            }
            Component msg = payload.enabled()
                    ? Component.literal("Easy Placing: ON").withStyle(ChatFormatting.GREEN)
                    : Component.literal("Easy Placing: OFF (Vanilla)").withStyle(ChatFormatting.YELLOW);
            serverPlayer.displayClientMessage(msg, true);
        });
    }
}

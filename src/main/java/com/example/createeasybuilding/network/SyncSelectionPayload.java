package com.example.createeasybuilding.network;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.data.EasyBeltSelection;
import com.example.createeasybuilding.data.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/**
 * Syncs the server's active Easy Belt selection to the owning client for preview rendering.
 */
public record SyncSelectionPayload(Optional<EasyBeltSelection> selection) implements CustomPacketPayload {

    public static final Type<SyncSelectionPayload> TYPE =
            new Type<>(CreateEasyBuilding.asResource("sync_selection"));

    public static final StreamCodec<ByteBuf, SyncSelectionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(EasyBeltSelection.STREAM_CODEC),
            SyncSelectionPayload::selection,
            SyncSelectionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(TYPE, STREAM_CODEC, SyncSelectionPayload::handleClient);
        registrar.playToServer(ToggleEasyPlacePayload.TYPE, ToggleEasyPlacePayload.STREAM_CODEC, ToggleEasyPlacePayload::handleServer);
        registrar.playToServer(TogglePalettePayload.TYPE, TogglePalettePayload.STREAM_CODEC, TogglePalettePayload::handleServer);
        registrar.playToServer(LoadToolboxHotbarPayload.TYPE, LoadToolboxHotbarPayload.STREAM_CODEC, LoadToolboxHotbarPayload::handleServer);
    }

    public static void send(ServerPlayer player, Optional<EasyBeltSelection> selection) {
        PacketDistributor.sendToPlayer(player, new SyncSelectionPayload(selection));
    }

    private static void handleClient(SyncSelectionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null) {
                ModAttachments.setSelection(context.player(), payload.selection());
            }
        });
    }
}

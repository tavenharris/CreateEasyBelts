package com.example.createeasybelts.data;

import com.example.createeasybelts.CreateEasyBelts;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Registers transient player attachments used to track Easy Belt selections.
 */
public final class ModAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, CreateEasyBelts.ID);

    public static final Supplier<AttachmentType<Optional<EasyBeltSelection>>> EASY_BELT_SELECTION =
            ATTACHMENT_TYPES.register("easy_belt_selection",
                    () -> AttachmentType.<Optional<EasyBeltSelection>>builder(Optional::empty).build());

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }

    public static Optional<EasyBeltSelection> getSelection(Player player) {
        return player.getData(EASY_BELT_SELECTION);
    }

    public static void setSelection(Player player, Optional<EasyBeltSelection> selection) {
        player.setData(EASY_BELT_SELECTION, selection);
    }
}

package com.example.createeasybuilding.data;

import com.example.createeasybuilding.CreateEasyBuilding;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Registers player attachments for active two-click selections, Easy Placing toggle,
 * and Palette Zoop mode.
 */
public final class ModAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, CreateEasyBuilding.ID);

    public static final Supplier<AttachmentType<Optional<EasyBeltSelection>>> EASY_BELT_SELECTION =
            ATTACHMENT_TYPES.register("easy_belt_selection",
                    () -> AttachmentType.<Optional<EasyBeltSelection>>builder(Optional::empty).build());

    public static final Supplier<AttachmentType<Boolean>> EASY_PLACE_ENABLED =
            ATTACHMENT_TYPES.register("easy_place_enabled",
                    () -> AttachmentType.builder(() -> true).build());

    public static final Supplier<AttachmentType<Boolean>> PALETTE_ZOOP_ENABLED =
            ATTACHMENT_TYPES.register("palette_zoop_enabled",
                    () -> AttachmentType.builder(() -> false).build());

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

    public static boolean isEasyPlaceEnabled(Player player) {
        return Boolean.TRUE.equals(player.getData(EASY_PLACE_ENABLED));
    }

    public static void setEasyPlaceEnabled(Player player, boolean enabled) {
        player.setData(EASY_PLACE_ENABLED, enabled);
    }

    public static boolean isPaletteZoopEnabled(Player player) {
        return Boolean.TRUE.equals(player.getData(PALETTE_ZOOP_ENABLED));
    }

    public static void setPaletteZoopEnabled(Player player, boolean enabled) {
        player.setData(PALETTE_ZOOP_ENABLED, enabled);
    }
}

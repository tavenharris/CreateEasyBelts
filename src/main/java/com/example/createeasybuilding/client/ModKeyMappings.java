package com.example.createeasybuilding.client;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.data.ModAttachments;
import com.example.createeasybuilding.network.ToggleEasyPlacePayload;
import com.example.createeasybuilding.network.TogglePalettePayload;
import com.example.createeasybuilding.toolbox.ToolboxHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.content.equipment.toolbox.RadialToolboxMenu;
import com.simibubi.create.content.equipment.toolbox.ToolboxBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Registers client keybinds for Easy Placing toggle, Palette Zoop toggle,
 * and Toolbox-to-Hotbar radial loading.
 */
public final class ModKeyMappings {

    public static final String CATEGORY = "key.categories." + CreateEasyBuilding.ID;

    public static final KeyMapping TOGGLE_EASY_PLACE = new KeyMapping(
            "key." + CreateEasyBuilding.ID + ".toggle_easy_place",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    public static final KeyMapping TOGGLE_PALETTE_ZOOP = new KeyMapping(
            "key." + CreateEasyBuilding.ID + ".toggle_palette_zoop",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY
    );

    public static final KeyMapping TOOLBOX_HOTBAR = new KeyMapping(
            "key." + CreateEasyBuilding.ID + ".toolbox_hotbar",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            CATEGORY
    );

    private ModKeyMappings() {
    }

    @EventBusSubscriber(modid = CreateEasyBuilding.ID, value = Dist.CLIENT)
    public static final class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_EASY_PLACE);
            event.register(TOGGLE_PALETTE_ZOOP);
            event.register(TOOLBOX_HOTBAR);
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) {
                return;
            }

            while (TOGGLE_EASY_PLACE.consumeClick()) {
                boolean next = !ModAttachments.isEasyPlaceEnabled(mc.player);
                ModAttachments.setEasyPlaceEnabled(mc.player, next);
                ToggleEasyPlacePayload.sendToServer(next);
            }

            while (TOGGLE_PALETTE_ZOOP.consumeClick()) {
                boolean next = !ModAttachments.isPaletteZoopEnabled(mc.player);
                ModAttachments.setPaletteZoopEnabled(mc.player, next);
                TogglePalettePayload.sendToServer(next);
            }

            if (TOOLBOX_HOTBAR.isDown()) {
                while (TOOLBOX_HOTBAR.consumeClick()) {
                    // Drain click queue so radial opens cleanly once
                }
                List<ToolboxBlockEntity> toolboxes = ToolboxHelper.getNearbyToolboxes(mc.level, mc.player);
                if (toolboxes.isEmpty()) {
                    mc.player.displayClientMessage(
                            Component.literal("No Create Toolboxes within range.").withStyle(ChatFormatting.YELLOW),
                            true
                    );
                } else {
                    RadialToolboxMenuHotbarBridge.hotbarLoadMode = true;
                    mc.setScreen(new RadialToolboxMenu(toolboxes, RadialToolboxMenu.State.SELECT_BOX, null));
                }
            }
        }
    }
}

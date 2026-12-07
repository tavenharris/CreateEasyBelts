package com.example.createeasybelts.client;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.network.ToggleEasyPlacePayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Registers client keybinds for toggling Easy Placing and opening the Production Rate Planner.
 */
public final class ModKeyMappings {

    public static final String CATEGORY = "key.categories." + CreateEasyBelts.ID;

    public static final KeyMapping TOGGLE_EASY_PLACE = new KeyMapping(
            "key." + CreateEasyBelts.ID + ".toggle_easy_place",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    public static final KeyMapping OPEN_PLANNER = new KeyMapping(
            "key." + CreateEasyBelts.ID + ".open_planner",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_P,
            CATEGORY
    );

    private ModKeyMappings() {
    }

    @EventBusSubscriber(modid = CreateEasyBelts.ID, value = Dist.CLIENT)
    public static final class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_EASY_PLACE);
            event.register(OPEN_PLANNER);
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                return;
            }

            while (TOGGLE_EASY_PLACE.consumeClick()) {
                boolean next = !ModAttachments.isEasyPlaceEnabled(mc.player);
                ModAttachments.setEasyPlaceEnabled(mc.player, next);
                ToggleEasyPlacePayload.sendToServer(next);
            }

            while (OPEN_PLANNER.consumeClick()) {
                mc.setScreen(new ProductionPlannerScreen());
            }
        }
    }
}

package com.example.createeasybuilding.client;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.data.PlacementCost;
import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;

/**
 * Renders a Create-native cost overlay above the hotbar using {@link AllGuiTextures#HOTSLOT}
 * and {@link BlueprintOverlayRenderer#drawItemStack}.
 */
@EventBusSubscriber(modid = CreateEasyBuilding.ID, value = Dist.CLIENT)
public final class CostOverlayRenderer {

    private static final int SLOT_STEP = 21;

    private static volatile List<PlacementCost.ItemRequirement> activeCosts = List.of();
    private static volatile String activeStatus = null;
    private static volatile boolean statusIsError = false;

    private CostOverlayRenderer() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                CreateEasyBuilding.asResource("cost_overlay"),
                CostOverlayRenderer::render
        );
    }

    public static void update(List<PlacementCost.ItemRequirement> costs, String status, boolean isError) {
        activeCosts = costs != null ? List.copyOf(costs) : List.of();
        activeStatus = status;
        statusIsError = isError;
    }

    public static void clear() {
        activeCosts = List.of();
        activeStatus = null;
        statusIsError = false;
    }

    private static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        List<PlacementCost.ItemRequirement> costs = activeCosts;
        String status = activeStatus;
        if (costs.isEmpty() && status == null) {
            return;
        }

        int centerX = guiGraphics.guiWidth() / 2;
        int slotY = guiGraphics.guiHeight() - 96;

        if (!costs.isEmpty()) {
            int totalWidth = costs.size() * SLOT_STEP;
            int x = centerX - totalWidth / 2;

            for (PlacementCost.ItemRequirement req : costs) {
                AllGuiTextures slotTex = req.isSatisfied()
                        ? AllGuiTextures.HOTSLOT_ACTIVE
                        : AllGuiTextures.HOTSLOT;
                slotTex.render(guiGraphics, x, slotY);

                ItemStack stack = new ItemStack(req.item());
                String countText = req.isSatisfied()
                        ? String.valueOf(req.required())
                        : ChatFormatting.RED.toString() + req.required();

                BlueprintOverlayRenderer.drawItemStack(guiGraphics, mc, x, slotY, stack, countText);
                x += SLOT_STEP;
            }
        }

        String displayStatus = status != null ? status : "Can Connect \u2714";
        int textColor = statusIsError ? 0xFFFF5555 : 0xFF55FF55;
        int textY = costs.isEmpty() ? slotY + 8 : slotY + 28;
        guiGraphics.drawCenteredString(mc.font, displayStatus, centerX, textY, textColor);
    }
}

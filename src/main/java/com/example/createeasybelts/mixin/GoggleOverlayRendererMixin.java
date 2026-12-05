package com.example.createeasybelts.mixin;

import com.example.createeasybelts.goggles.GoggleThroughputHelper;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Hooks both {@code IHaveHoveringInformation.addToTooltip} (for KineticBlockEntities like belts
 * and machines) and {@code TrainRelocator.addToTooltip} (for non-hovering blocks like funnels
 * and tunnels) so every target displays live throughput inside Create's Goggles tooltip.
 */
@Mixin(value = GoggleOverlayRenderer.class, remap = false)
public abstract class GoggleOverlayRendererMixin {

    @ModifyExpressionValue(
            method = "renderOverlay",
            at = {
                    @At(
                            value = "INVOKE",
                            target = "Lcom/simibubi/create/api/equipment/goggles/IHaveHoveringInformation;addToTooltip(Ljava/util/List;Z)Z"
                    ),
                    @At(
                            value = "INVOKE",
                            target = "Lcom/simibubi/create/content/trains/entity/TrainRelocator;addToTooltip(Ljava/util/List;Z)Z"
                    )
            }
    )
    private static boolean createeasybelts$appendThroughput(
            boolean original,
            @Local BlockEntity be,
            @Local List<Component> tooltip
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !GogglesItem.isWearingGoggles(mc.player) || be == null) {
            return original;
        }

        int beforeSize = tooltip.size();
        if (be instanceof BeltBlockEntity belt) {
            GoggleThroughputHelper.appendBeltTooltip(belt, tooltip);
        } else if (be instanceof BeltTunnelBlockEntity tunnel) {
            GoggleThroughputHelper.appendTunnelTooltip(tunnel, tooltip);
        } else if (be instanceof FunnelBlockEntity funnel) {
            GoggleThroughputHelper.appendFunnelTooltip(funnel, tooltip);
        } else {
            GoggleThroughputHelper.appendMachineTooltip(be, tooltip);
        }

        return original || tooltip.size() > beforeSize;
    }
}

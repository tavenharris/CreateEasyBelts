package com.example.createeasybelts.client;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.belt.BeltPathPlanner;
import com.example.createeasybelts.belt.BeltPlacer;
import com.example.createeasybelts.data.EasyBeltSelection;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.event.BeltInteractionHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Optional;

/**
 * Renders a client-side wireframe preview of the planned shafts and belts
 * while the player has an active Easy Belt start selection.
 */
@EventBusSubscriber(modid = CreateEasyBelts.ID, value = Dist.CLIENT)
public final class BeltPreviewRenderer {

    private BeltPreviewRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        boolean holdingBelt = player.getMainHandItem().is(AllItems.BELT_CONNECTOR.get())
                || player.getOffhandItem().is(AllItems.BELT_CONNECTOR.get());
        if (!holdingBelt) {
            return;
        }

        Optional<EasyBeltSelection> selectionOpt = ModAttachments.getSelection(player);
        if (selectionOpt.isEmpty()) {
            return;
        }

        EasyBeltSelection selection = selectionOpt.get();
        PoseStack poseStack = event.getPoseStack();
        Vec3 cameraPos = event.getCamera().getPosition();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        // Highlight the start position in cyan
        renderBox(poseStack, consumer, selection.startPos(), 0.02, 0.2f, 0.9f, 1.0f, 0.95f);

        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos clicked = hit.getBlockPos();
            BlockState clickedState = mc.level.getBlockState(clicked);
            BlockPos targetPos = BeltInteractionHandler.resolveTargetPos(mc.level, clicked, hit.getDirection(), clickedState);

            BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                    selection.startPos(),
                    targetPos,
                    selection.preferredDir(),
                    BeltConnectorItem.maxLength()
            );

            if (plan.isValid()) {
                BeltPlacer.ValidationResult validation = BeltPlacer.validate(mc.level, player, plan);
                float r = validation.valid() ? 0.25f : 1.0f;
                float g = validation.valid() ? 0.95f : 0.25f;
                float b = validation.valid() ? 0.35f : 0.25f;

                for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
                    for (BlockPos pos : segment.blocks()) {
                        boolean isShaft = pos.equals(segment.from()) || pos.equals(segment.to());
                        double inflate = isShaft ? 0.015 : -0.12;
                        renderBox(poseStack, consumer, pos, inflate, r, g, b, 0.85f);
                    }
                }
            } else {
                renderBox(poseStack, consumer, targetPos, 0.01, 1.0f, 0.25f, 0.25f, 0.9f);
            }
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }

    private static void renderBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            BlockPos pos,
            double inflate,
            float r,
            float g,
            float b,
            float a
    ) {
        AABB box = new AABB(pos).inflate(inflate);
        LevelRenderer.renderLineBox(poseStack, consumer, box, r, g, b, a);
    }
}

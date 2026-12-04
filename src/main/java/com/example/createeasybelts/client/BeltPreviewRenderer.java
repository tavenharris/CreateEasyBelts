package com.example.createeasybelts.client;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.belt.BeltPathPlanner;
import com.example.createeasybelts.belt.BeltPlacer;
import com.example.createeasybelts.data.EasyBeltSelection;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.event.BeltInteractionHandler;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * Spawns client-side vanilla dust particles in a continuous line to preview
 * the start marker, planned shafts, and belt segments.
 */
@EventBusSubscriber(modid = CreateEasyBelts.ID, value = Dist.CLIENT)
public final class BeltPreviewRenderer {

    private static final double PARTICLE_STEP = 0.25;

    private static final DustParticleOptions START_PARTICLE =
            new DustParticleOptions(new Vector3f(0.2f, 0.9f, 1.0f), 1.3f);
    private static final DustParticleOptions VALID_BELT_PARTICLE =
            new DustParticleOptions(new Vector3f(0.25f, 0.95f, 0.35f), 0.9f);
    private static final DustParticleOptions VALID_SHAFT_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.2f), 1.3f);
    private static final DustParticleOptions INVALID_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0f, 0.25f, 0.25f), 0.95f);

    private static int tickCounter = 0;

    private BeltPreviewRenderer() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            return;
        }

        if (++tickCounter % 2 != 0) {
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
        spawnPoint(level, Vec3.atCenterOf(selection.startPos()), START_PARTICLE);

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos clicked = hit.getBlockPos();
        BlockState clickedState = level.getBlockState(clicked);
        BlockPos targetPos = BeltInteractionHandler.resolveTargetPos(level, clicked, hit.getDirection(), clickedState);

        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                selection.startPos(),
                targetPos,
                selection.preferredDir(),
                BeltConnectorItem.maxLength()
        );

        if (!plan.isValid()) {
            spawnPoint(level, Vec3.atCenterOf(targetPos), INVALID_PARTICLE);
            return;
        }

        boolean valid = BeltPlacer.validate(level, player, plan).valid();
        DustParticleOptions lineParticle = valid ? VALID_BELT_PARTICLE : INVALID_PARTICLE;
        DustParticleOptions shaftParticle = valid ? VALID_SHAFT_PARTICLE : INVALID_PARTICLE;

        List<BeltPathPlanner.BeltSegment> segments = plan.segments();
        for (int i = 0; i < segments.size(); i++) {
            BeltPathPlanner.BeltSegment segment = segments.get(i);
            Vec3 from = Vec3.atCenterOf(segment.from());
            Vec3 to = Vec3.atCenterOf(segment.to());

            spawnLine(level, from, to, lineParticle);
            spawnPoint(level, from, shaftParticle);
            spawnPoint(level, to, shaftParticle);

            // Bridge the 1-block handoff between consecutive segments so the preview forms one continuous line
            if (i + 1 < segments.size()) {
                Vec3 nextFrom = Vec3.atCenterOf(segments.get(i + 1).from());
                spawnLine(level, to, nextFrom, lineParticle);
            }
        }
    }

    private static void spawnLine(Level level, Vec3 from, Vec3 to, DustParticleOptions particle) {
        double distance = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(distance / PARTICLE_STEP));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 point = from.lerp(to, t);
            spawnPoint(level, point, particle);
        }
    }

    private static void spawnPoint(Level level, Vec3 point, DustParticleOptions particle) {
        level.addParticle(particle, point.x, point.y, point.z, 0.0, 0.0, 0.0);
    }
}

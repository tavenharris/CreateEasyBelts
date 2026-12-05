package com.example.createeasybelts.client;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.belt.BeltPathPlanner;
import com.example.createeasybelts.belt.BeltPlacer;
import com.example.createeasybelts.belt.FunnelHelper;
import com.example.createeasybelts.chute.ChutePlacer;
import com.example.createeasybelts.data.EasyBeltSelection;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.event.BeltInteractionHandler;
import com.example.createeasybelts.pipe.PipePathPlanner;
import com.example.createeasybelts.pipe.PipePlacer;
import com.simibubi.create.AllBlocks;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Spawns client-side vanilla dust particles in a continuous line to preview
 * the active two-click placement and updates {@link CostOverlayRenderer}.
 */
@EventBusSubscriber(modid = CreateEasyBelts.ID, value = Dist.CLIENT)
public final class BeltPreviewRenderer {

    private static final double PARTICLE_STEP = 0.25;

    private static final DustParticleOptions START_PARTICLE =
            new DustParticleOptions(new Vector3f(0.2f, 0.9f, 1.0f), 1.3f);
    private static final DustParticleOptions VALID_LINE_PARTICLE =
            new DustParticleOptions(new Vector3f(0.25f, 0.95f, 0.35f), 0.9f);
    private static final DustParticleOptions VALID_ENDPOINT_PARTICLE =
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
            CostOverlayRenderer.clear();
            return;
        }

        Optional<EasyBeltSelection> selectionOpt = ModAttachments.getSelection(player);
        if (selectionOpt.isEmpty()) {
            CostOverlayRenderer.clear();
            return;
        }

        EasyBeltSelection selection = selectionOpt.get();
        if (!isHoldingMatchingTool(player, selection.mode())) {
            CostOverlayRenderer.clear();
            return;
        }

        boolean spawnParticles = (++tickCounter % 2 == 0);
        if (spawnParticles) {
            spawnPoint(level, Vec3.atCenterOf(selection.startPos()), START_PARTICLE);
        }

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            CostOverlayRenderer.clear();
            return;
        }

        BlockPos clicked = hit.getBlockPos();
        BlockState clickedState = level.getBlockState(clicked);

        switch (selection.mode()) {
            case BELT -> {
                Optional<FunnelHelper.FunnelPlacement> endFunnel =
                        FunnelHelper.detectForClick(level, clicked, hit.getDirection(), false);
                BlockPos targetPos = endFunnel.map(FunnelHelper.FunnelPlacement::beltEndpointPos)
                        .orElseGet(() -> BeltInteractionHandler.resolveTargetPos(level, clicked, hit.getDirection(), clickedState));
                previewBelt(level, player, selection, targetPos, endFunnel, spawnParticles);
            }
            case CHUTE -> previewChute(
                    level, player, selection,
                    BeltInteractionHandler.resolveTargetPos(level, clicked, hit.getDirection(), clickedState),
                    spawnParticles
            );
            case PIPE -> previewPipe(
                    level, player, selection,
                    BeltInteractionHandler.resolveTargetPos(level, clicked, hit.getDirection(), clickedState),
                    spawnParticles
            );
        }
    }

    private static void previewBelt(
            Level level,
            Player player,
            EasyBeltSelection selection,
            BlockPos targetPos,
            Optional<FunnelHelper.FunnelPlacement> endFunnel,
            boolean spawnParticles
    ) {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                selection.startPos(),
                targetPos,
                selection.preferredDir(),
                BeltConnectorItem.maxLength()
        );

        if (!plan.isValid()) {
            CostOverlayRenderer.update(List.of(), plan.errorMessage().orElse("Invalid path"), true);
            if (spawnParticles) {
                spawnPoint(level, Vec3.atCenterOf(targetPos), INVALID_PARTICLE);
            }
            return;
        }

        List<FunnelHelper.FunnelPlacement> funnels = new ArrayList<>(2);
        selection.startFunnel().ifPresent(funnels::add);
        endFunnel.ifPresent(funnels::add);

        BeltPlacer.ValidationResult validation = BeltPlacer.validate(level, player, plan, funnels);
        CostOverlayRenderer.update(
                validation.costs(),
                validation.errorMessage().orElse(null),
                !validation.valid()
        );

        if (!spawnParticles) {
            return;
        }

        DustParticleOptions lineParticle = validation.valid() ? VALID_LINE_PARTICLE : INVALID_PARTICLE;
        DustParticleOptions shaftParticle = validation.valid() ? VALID_ENDPOINT_PARTICLE : INVALID_PARTICLE;

        List<BeltPathPlanner.BeltSegment> segments = plan.segments();
        for (int i = 0; i < segments.size(); i++) {
            BeltPathPlanner.BeltSegment segment = segments.get(i);
            Vec3 from = Vec3.atCenterOf(segment.from());
            Vec3 to = Vec3.atCenterOf(segment.to());

            spawnLine(level, from, to, lineParticle);
            spawnPoint(level, from, shaftParticle);
            spawnPoint(level, to, shaftParticle);

            if (i + 1 < segments.size()) {
                Vec3 nextFrom = Vec3.atCenterOf(segments.get(i + 1).from());
                spawnLine(level, to, nextFrom, lineParticle);
            }
        }
    }

    private static void previewChute(
            Level level,
            Player player,
            EasyBeltSelection selection,
            BlockPos targetPos,
            boolean spawnParticles
    ) {
        ChutePlacer.ChutePlan plan = ChutePlacer.plan(selection.startPos(), targetPos);
        if (!plan.isValid()) {
            CostOverlayRenderer.update(List.of(), plan.errorMessage().orElse("Invalid chute stack"), true);
            if (spawnParticles) {
                spawnPoint(level, Vec3.atCenterOf(targetPos), INVALID_PARTICLE);
            }
            return;
        }

        ChutePlacer.ValidationResult validation = ChutePlacer.validate(level, player, plan);
        CostOverlayRenderer.update(
                validation.costs(),
                validation.errorMessage().orElse(null),
                !validation.valid()
        );

        if (!spawnParticles) {
            return;
        }

        DustParticleOptions lineParticle = validation.valid() ? VALID_LINE_PARTICLE : INVALID_PARTICLE;
        Vec3 from = Vec3.atCenterOf(plan.positions().get(0));
        Vec3 to = Vec3.atCenterOf(plan.positions().get(plan.positions().size() - 1));
        spawnLine(level, from, to, lineParticle);
    }

    private static void previewPipe(
            Level level,
            Player player,
            EasyBeltSelection selection,
            BlockPos targetPos,
            boolean spawnParticles
    ) {
        PipePathPlanner.PipePlan plan = PipePathPlanner.plan(
                selection.startPos(),
                targetPos,
                selection.preferredDir()
        );
        if (!plan.isValid()) {
            CostOverlayRenderer.update(List.of(), plan.errorMessage().orElse("Invalid pipe path"), true);
            if (spawnParticles) {
                spawnPoint(level, Vec3.atCenterOf(targetPos), INVALID_PARTICLE);
            }
            return;
        }

        PipePlacer.ValidationResult validation = PipePlacer.validate(level, player, plan);
        CostOverlayRenderer.update(
                validation.costs(),
                validation.errorMessage().orElse(null),
                !validation.valid()
        );

        if (!spawnParticles) {
            return;
        }

        DustParticleOptions lineParticle = validation.valid() ? VALID_LINE_PARTICLE : INVALID_PARTICLE;
        List<BlockPos> positions = plan.positions();
        for (int i = 0; i + 1 < positions.size(); i++) {
            spawnLine(level, Vec3.atCenterOf(positions.get(i)), Vec3.atCenterOf(positions.get(i + 1)), lineParticle);
        }
        for (BlockPos pumpPos : validation.pumpPositions().keySet()) {
            spawnPoint(level, Vec3.atCenterOf(pumpPos), VALID_ENDPOINT_PARTICLE);
        }
    }

    private static boolean isHoldingMatchingTool(Player player, EasyBeltSelection.ToolMode mode) {
        var item = switch (mode) {
            case BELT -> AllItems.BELT_CONNECTOR.get();
            case CHUTE -> AllBlocks.CHUTE.asItem();
            case PIPE -> AllBlocks.FLUID_PIPE.asItem();
        };
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }

    private static void spawnLine(Level level, Vec3 from, Vec3 to, DustParticleOptions particle) {
        double distance = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(distance / PARTICLE_STEP));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            spawnPoint(level, from.lerp(to, t), particle);
        }
    }

    private static void spawnPoint(Level level, Vec3 point, DustParticleOptions particle) {
        level.addParticle(particle, point.x, point.y, point.z, 0.0, 0.0, 0.0);
    }
}

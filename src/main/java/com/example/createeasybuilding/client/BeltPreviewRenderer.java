package com.example.createeasybuilding.client;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.belt.BeltPathPlanner;
import com.example.createeasybuilding.belt.BeltPlacer;
import com.example.createeasybuilding.belt.FunnelHelper;
import com.example.createeasybuilding.chute.ChutePlacer;
import com.example.createeasybuilding.data.EasyBeltSelection;
import com.example.createeasybuilding.data.ModAttachments;
import com.example.createeasybuilding.event.BeltInteractionHandler;
import com.example.createeasybuilding.pipe.PipePathPlanner;
import com.example.createeasybuilding.pipe.PipePlacer;
import com.example.createeasybuilding.zoop.ZoopPlacer;
import com.example.createeasybuilding.zoop.ZoopPlanner;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * Spawns client-side vanilla dust particles to preview active two-click placements
 * (Belts, Chutes, Pipes, and 2D Zoop rectangles) and updates {@link CostOverlayRenderer}.
 */
@EventBusSubscriber(modid = CreateEasyBuilding.ID, value = Dist.CLIENT)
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

        if (selection.mode() == EasyBeltSelection.ToolMode.ZOOP) {
            previewZoop(level, player, selection, spawnParticles);
            return;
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
            default -> {
            }
        }
    }

    private static void previewZoop(
            Level level,
            Player player,
            EasyBeltSelection selection,
            boolean spawnParticles
    ) {
        ZoopPlanner.ZoopPlan plan = ZoopPlanner.planFromLook(
                selection.startPos(),
                selection.clickedFace(),
                selection.preferredDir(),
                player.getEyePosition(),
                player.getLookAngle()
        );

        boolean paletteMode = ModAttachments.isPaletteZoopEnabled(player);
        List<Item> palette = ZoopPlacer.resolvePalette(player, player.getMainHandItem(), paletteMode);
        ZoopPlacer.ValidationResult validation = ZoopPlacer.validate(
                level, player, plan, palette, selection.paletteSeed()
        );

        String label = validation.errorMessage().orElse(
                plan.width() + "x" + plan.height()
                        + (paletteMode ? " (Shuffle)" : "")
                        + " \u2714"
        );
        CostOverlayRenderer.update(validation.costs(), label, !validation.valid());

        if (!spawnParticles) {
            return;
        }

        DustParticleOptions lineParticle = validation.valid() ? VALID_LINE_PARTICLE : INVALID_PARTICLE;
        DustParticleOptions cornerParticle = validation.valid() ? VALID_ENDPOINT_PARTICLE : INVALID_PARTICLE;

        BlockPos s = plan.startPos();
        BlockPos e = plan.endPos();
        BlockPos c1;
        BlockPos c2;
        switch (plan.plane()) {
            case XZ_FLOOR -> {
                c1 = new BlockPos(e.getX(), s.getY(), s.getZ());
                c2 = new BlockPos(s.getX(), s.getY(), e.getZ());
            }
            case XY_WALL -> {
                c1 = new BlockPos(e.getX(), s.getY(), s.getZ());
                c2 = new BlockPos(s.getX(), e.getY(), s.getZ());
            }
            case ZY_WALL -> {
                c1 = new BlockPos(s.getX(), s.getY(), e.getZ());
                c2 = new BlockPos(s.getX(), e.getY(), s.getZ());
            }
            default -> throw new IllegalStateException();
        }

        Vec3 vs = Vec3.atCenterOf(s);
        Vec3 vc1 = Vec3.atCenterOf(c1);
        Vec3 ve = Vec3.atCenterOf(e);
        Vec3 vc2 = Vec3.atCenterOf(c2);

        spawnLine(level, vs, vc1, lineParticle);
        spawnLine(level, vc1, ve, lineParticle);
        spawnLine(level, ve, vc2, lineParticle);
        spawnLine(level, vc2, vs, lineParticle);
        spawnPoint(level, ve, cornerParticle);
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
        ItemStack main = player.getMainHandItem();
        return switch (mode) {
            case BELT -> main.is(AllItems.BELT_CONNECTOR.get());
            case CHUTE -> main.is(AllBlocks.CHUTE.asItem());
            case PIPE -> main.is(AllBlocks.FLUID_PIPE.asItem());
            case ZOOP -> ZoopPlacer.isSupportedBuildingBlock(main);
        };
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

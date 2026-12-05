package com.example.createeasybelts.event;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.belt.BeltPathPlanner;
import com.example.createeasybelts.belt.BeltPlacer;
import com.example.createeasybelts.belt.FunnelHelper;
import com.example.createeasybelts.chute.ChutePlacer;
import com.example.createeasybelts.data.EasyBeltSelection;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.network.SyncSelectionPayload;
import com.example.createeasybelts.pipe.PipePathPlanner;
import com.example.createeasybelts.pipe.PipePlacer;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Handles two-click Easy Belt, Chute stack, and Fluid Pipe placement.
 */
@EventBusSubscriber(modid = CreateEasyBelts.ID)
public final class BeltInteractionHandler {

    private BeltInteractionHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EasyBeltSelection.ToolMode toolMode = getToolMode(event.getItemStack());
        if (toolMode == null) {
            return;
        }

        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        Optional<EasyBeltSelection> current = ModAttachments.getSelection(player);

        if (current.isEmpty() && toolMode == EasyBeltSelection.ToolMode.BELT && ShaftBlock.isShaft(clickedState)) {
            return;
        }

        // For Chutes and Pipes, require Sneak + Right-Click to begin two-click placement
        if (current.isEmpty()
                && (toolMode == EasyBeltSelection.ToolMode.CHUTE || toolMode == EasyBeltSelection.ToolMode.PIPE)
                && !player.isShiftKeyDown()) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));

        if (level.isClientSide()) {
            return;
        }

        if (current.isEmpty() || current.get().mode() != toolMode) {
            Optional<FunnelHelper.FunnelPlacement> startFunnel = toolMode == EasyBeltSelection.ToolMode.BELT
                    ? FunnelHelper.detectForClick(level, clickedPos, event.getFace(), true)
                    : Optional.empty();
            BlockPos startPos = startFunnel.map(FunnelHelper.FunnelPlacement::beltEndpointPos)
                    .orElseGet(() -> resolveTargetPos(level, clickedPos, event.getFace(), clickedState));

            EasyBeltSelection selection = new EasyBeltSelection(toolMode, startPos, player.getDirection(), startFunnel);
            ModAttachments.setSelection(player, Optional.of(selection));
            if (player instanceof ServerPlayer serverPlayer) {
                SyncSelectionPayload.send(serverPlayer, Optional.of(selection));
            }
            String label = switch (toolMode) {
                case BELT -> "Easy Belt";
                case CHUTE -> "Chute Stack";
                case PIPE -> "Fluid Pipe";
            };
            player.displayClientMessage(
                    Component.literal(label + " start set at " + startPos.toShortString()
                            + ". Right-click end (Sneak+Right-Click air to cancel).")
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
            return;
        }

        EasyBeltSelection startSelection = current.get();
        clearSelection(player);

        switch (toolMode) {
            case BELT -> {
                Optional<FunnelHelper.FunnelPlacement> endFunnel =
                        FunnelHelper.detectForClick(level, clickedPos, event.getFace(), false);
                BlockPos endPos = endFunnel.map(FunnelHelper.FunnelPlacement::beltEndpointPos)
                        .orElseGet(() -> resolveTargetPos(level, clickedPos, event.getFace(), clickedState));
                handleBeltPlacement(level, player, startSelection, endPos, endFunnel);
            }
            case CHUTE -> handleChutePlacement(
                    level, player, startSelection, resolveTargetPos(level, clickedPos, event.getFace(), clickedState)
            );
            case PIPE -> handlePipePlacement(
                    level, player, startSelection, resolveTargetPos(level, clickedPos, event.getFace(), clickedState)
            );
        }
    }

    private static void handleBeltPlacement(
            Level level,
            Player player,
            EasyBeltSelection startSelection,
            BlockPos targetPos,
            Optional<FunnelHelper.FunnelPlacement> endFunnel
    ) {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                startSelection.startPos(),
                targetPos,
                startSelection.preferredDir(),
                BeltConnectorItem.maxLength()
        );

        List<FunnelHelper.FunnelPlacement> funnels = new ArrayList<>(2);
        startSelection.startFunnel().ifPresent(funnels::add);
        endFunnel.ifPresent(funnels::add);

        BeltPlacer.ValidationResult result = BeltPlacer.tryPlace(level, player, plan, funnels);
        if (!result.valid()) {
            player.displayClientMessage(
                    Component.literal(result.errorMessage().orElse("Cannot place belt here."))
                            .withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            String msg = "Placed " + result.requiredBelts() + " belt(s), " + result.requiredShafts() + " shaft(s)"
                    + (result.requiredFunnels() > 0 ? ", " + result.requiredFunnels() + " funnel(s)." : ".");
            player.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.GREEN), true);
        }
    }

    private static void handleChutePlacement(
            Level level,
            Player player,
            EasyBeltSelection startSelection,
            BlockPos targetPos
    ) {
        ChutePlacer.ChutePlan plan = ChutePlacer.plan(startSelection.startPos(), targetPos);
        ChutePlacer.ValidationResult result = ChutePlacer.tryPlace(level, player, plan);
        if (!result.valid()) {
            player.displayClientMessage(
                    Component.literal(result.errorMessage().orElse("Cannot place chutes here."))
                            .withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.literal("Placed " + result.requiredChutes() + " chute(s).")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    private static void handlePipePlacement(
            Level level,
            Player player,
            EasyBeltSelection startSelection,
            BlockPos targetPos
    ) {
        PipePathPlanner.PipePlan plan = PipePathPlanner.plan(
                startSelection.startPos(),
                targetPos,
                startSelection.preferredDir()
        );
        PipePlacer.ValidationResult result = PipePlacer.tryPlace(level, player, plan);
        if (!result.valid()) {
            player.displayClientMessage(
                    Component.literal(result.errorMessage().orElse("Cannot place pipes here."))
                            .withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            String msg = "Placed " + result.requiredPipes() + " pipe(s)"
                    + (result.requiredPumps() > 0 ? ", " + result.requiredPumps() + " pump(s)." : ".");
            player.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.GREEN), true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (getToolMode(event.getItemStack()) == null) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || ModAttachments.getSelection(player).isEmpty()) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));

        if (!event.getLevel().isClientSide()) {
            clearSelection(player);
            player.displayClientMessage(
                    Component.literal("Selection cleared.").withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        Optional<EasyBeltSelection> current = ModAttachments.getSelection(player);
        if (current.isEmpty()) {
            return;
        }
        EasyBeltSelection.ToolMode mode = current.get().mode();
        if (getToolMode(player.getMainHandItem()) != mode && getToolMode(player.getOffhandItem()) != mode) {
            clearSelection(player);
        }
    }

    public static BlockPos resolveTargetPos(Level level, BlockPos clickedPos, Direction face, BlockState clickedState) {
        if (clickedState.getBlock() instanceof AbstractFunnelBlock) {
            return clickedPos.below();
        }
        if (ShaftBlock.isShaft(clickedState) || clickedState.canBeReplaced()) {
            return clickedPos;
        }
        return face != null ? clickedPos.relative(face) : clickedPos.above();
    }

    private static EasyBeltSelection.ToolMode getToolMode(ItemStack stack) {
        if (stack.is(AllItems.BELT_CONNECTOR.get())) {
            return EasyBeltSelection.ToolMode.BELT;
        }
        if (stack.is(AllBlocks.CHUTE.asItem())) {
            return EasyBeltSelection.ToolMode.CHUTE;
        }
        if (stack.is(AllBlocks.FLUID_PIPE.asItem())) {
            return EasyBeltSelection.ToolMode.PIPE;
        }
        return null;
    }

    private static void clearSelection(Player player) {
        ModAttachments.setSelection(player, Optional.empty());
        if (player instanceof ServerPlayer serverPlayer) {
            SyncSelectionPayload.send(serverPlayer, Optional.empty());
        }
    }
}

package com.example.createeasybuilding.event;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.belt.BeltPathPlanner;
import com.example.createeasybuilding.belt.BeltPlacer;
import com.example.createeasybuilding.belt.FunnelHelper;
import com.example.createeasybuilding.chute.ChutePlacer;
import com.example.createeasybuilding.data.EasyBeltSelection;
import com.example.createeasybuilding.data.ModAttachments;
import com.example.createeasybuilding.network.SyncSelectionPayload;
import com.example.createeasybuilding.pipe.PipePathPlanner;
import com.example.createeasybuilding.pipe.PipePlacer;
import com.example.createeasybuilding.zoop.ZoopPlacer;
import com.example.createeasybuilding.zoop.ZoopPlanner;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Handles two-click placement for Belts, Chutes, Fluid Pipes, and 2D Zooping (with Palette support).
 */
@EventBusSubscriber(modid = CreateEasyBuilding.ID)
public final class BeltInteractionHandler {

    private BeltInteractionHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        EasyBeltSelection.ToolMode toolMode = getToolMode(event.getItemStack());
        if (toolMode == null) {
            return;
        }

        Player player = event.getEntity();
        if (!ModAttachments.isEasyPlaceEnabled(player)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        Optional<EasyBeltSelection> current = ModAttachments.getSelection(player);

        if (current.isEmpty() && toolMode == EasyBeltSelection.ToolMode.BELT && ShaftBlock.isShaft(clickedState)) {
            return;
        }

        // Let normal right-clicks open Chests, Toolboxes, Furnaces, etc. when starting Zoop
        if (current.isEmpty() && toolMode == EasyBeltSelection.ToolMode.ZOOP
                && !player.isShiftKeyDown() && level.getBlockEntity(clickedPos) != null) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));

        if (level.isClientSide()) {
            return;
        }

        Direction face = event.getFace() != null ? event.getFace() : Direction.UP;

        if (current.isEmpty() || current.get().mode() != toolMode) {
            Optional<FunnelHelper.FunnelPlacement> startFunnel = toolMode == EasyBeltSelection.ToolMode.BELT
                    ? FunnelHelper.detectForClick(level, clickedPos, face, true)
                    : Optional.empty();
            BlockPos startPos = startFunnel.map(FunnelHelper.FunnelPlacement::beltEndpointPos)
                    .orElseGet(() -> resolveTargetPos(level, clickedPos, face, clickedState));

            long paletteSeed = level.getRandom().nextLong();
            EasyBeltSelection selection = new EasyBeltSelection(
                    toolMode, startPos, player.getDirection(), face, paletteSeed, startFunnel
            );
            ModAttachments.setSelection(player, Optional.of(selection));
            if (player instanceof ServerPlayer serverPlayer) {
                SyncSelectionPayload.send(serverPlayer, Optional.of(selection));
            }
            String label = switch (toolMode) {
                case BELT -> "Easy Belt";
                case CHUTE -> "Chute Stack";
                case PIPE -> "Fluid Pipe";
                case ZOOP -> ModAttachments.isPaletteZoopEnabled(player) ? "Shuffle Zoop" : "2D Zoop";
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
                        FunnelHelper.detectForClick(level, clickedPos, face, false);
                BlockPos endPos = endFunnel.map(FunnelHelper.FunnelPlacement::beltEndpointPos)
                        .orElseGet(() -> resolveTargetPos(level, clickedPos, face, clickedState));
                handleBeltPlacement(level, player, startSelection, endPos, endFunnel);
            }
            case CHUTE -> handleChutePlacement(
                    level, player, startSelection, resolveTargetPos(level, clickedPos, face, clickedState)
            );
            case PIPE -> handlePipePlacement(
                    level, player, startSelection, resolveTargetPos(level, clickedPos, face, clickedState)
            );
            case ZOOP -> handleZoopPlacement(level, player, startSelection, event.getItemStack());
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        EasyBeltSelection.ToolMode toolMode = getToolMode(event.getItemStack());
        if (toolMode == null) {
            return;
        }
        Player player = event.getEntity();
        Optional<EasyBeltSelection> current = ModAttachments.getSelection(player);
        if (!ModAttachments.isEasyPlaceEnabled(player) || current.isEmpty()) {
            return;
        }

        // Sneak + Right-Click air cancels any active selection
        if (player.isShiftKeyDown()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
            if (!event.getLevel().isClientSide()) {
                clearSelection(player);
                player.displayClientMessage(
                        Component.literal("Selection cleared.").withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            return;
        }

        // Allow finishing a 2D Zoop wall in mid-air (without requiring a solid block behind the cursor)
        if (current.get().mode() == EasyBeltSelection.ToolMode.ZOOP && toolMode == EasyBeltSelection.ToolMode.ZOOP) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
            if (!event.getLevel().isClientSide()) {
                EasyBeltSelection startSelection = current.get();
                clearSelection(player);
                handleZoopPlacement(event.getLevel(), player, startSelection, event.getItemStack());
            }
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

    private static void handleZoopPlacement(
            Level level,
            Player player,
            EasyBeltSelection startSelection,
            ItemStack heldStack
    ) {
        ZoopPlanner.ZoopPlan plan = ZoopPlanner.planFromLook(
                startSelection.startPos(),
                startSelection.clickedFace(),
                startSelection.preferredDir(),
                player.getEyePosition(),
                player.getLookAngle()
        );

        boolean paletteMode = ModAttachments.isPaletteZoopEnabled(player);
        List<Item> palette = ZoopPlacer.resolvePalette(player, heldStack, paletteMode);
        ZoopPlacer.ValidationResult result = ZoopPlacer.tryPlace(
                level, player, plan, startSelection.clickedFace(), palette, startSelection.paletteSeed()
        );

        if (!result.valid()) {
            player.displayClientMessage(
                    Component.literal(result.errorMessage().orElse("Cannot zoop here."))
                            .withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.literal("Placed " + plan.width() + "x" + plan.height()
                            + " (" + result.totalBlocks() + " blocks).").withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!ModAttachments.isPaletteZoopEnabled(player)) {
            return;
        }
        Inventory inv = player.getInventory();
        if (inv.selected < 0 || inv.selected >= 8) {
            return;
        }
        ItemStack placedStack = new ItemStack(event.getPlacedBlock().getBlock());
        if (!ZoopPlacer.isSupportedBuildingBlock(placedStack)) {
            return;
        }

        List<Integer> candidates = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            if (ZoopPlacer.isSupportedBuildingBlock(inv.getItem(i))) {
                candidates.add(i);
            }
        }
        if (candidates.isEmpty()) {
            return;
        }

        int nextSlot = candidates.get(player.level().getRandom().nextInt(candidates.size()));
        if (nextSlot != inv.selected) {
            inv.selected = nextSlot;
            player.connection.send(new ClientboundSetCarriedItemPacket(nextSlot));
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
        if (getToolMode(player.getMainHandItem()) != mode) {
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
        if (ZoopPlacer.isSupportedBuildingBlock(stack)) {
            return EasyBeltSelection.ToolMode.ZOOP;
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

package com.example.createeasybelts.event;

import com.example.createeasybelts.CreateEasyBelts;
import com.example.createeasybelts.belt.BeltPathPlanner;
import com.example.createeasybelts.belt.BeltPlacer;
import com.example.createeasybelts.data.EasyBeltSelection;
import com.example.createeasybelts.data.ModAttachments;
import com.example.createeasybelts.network.SyncSelectionPayload;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;

/**
 * Handles two-click Easy Belt placement when holding Create's Mechanical Belt.
 */
@EventBusSubscriber(modid = CreateEasyBelts.ID)
public final class BeltInteractionHandler {

    private BeltInteractionHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(AllItems.BELT_CONNECTOR.get())) {
            return;
        }

        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        Optional<EasyBeltSelection> current = ModAttachments.getSelection(player);

        // Let vanilla Create handle normal shaft-to-shaft linking when no Easy Belt selection is active
        if (current.isEmpty() && ShaftBlock.isShaft(clickedState)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));

        if (level.isClientSide()) {
            return;
        }

        BlockPos targetPos = resolveTargetPos(level, clickedPos, event.getFace(), clickedState);

        if (current.isEmpty()) {
            EasyBeltSelection selection = new EasyBeltSelection(targetPos, player.getDirection());
            ModAttachments.setSelection(player, Optional.of(selection));
            if (player instanceof ServerPlayer serverPlayer) {
                SyncSelectionPayload.send(serverPlayer, Optional.of(selection));
            }
            player.displayClientMessage(
                    Component.literal("Easy Belt start set at " + targetPos.toShortString()
                            + ". Right-click end (Sneak+Right-Click air to cancel).")
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
            return;
        }

        EasyBeltSelection startSelection = current.get();
        clearSelection(player);

        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                startSelection.startPos(),
                targetPos,
                startSelection.preferredDir(),
                BeltConnectorItem.maxLength()
        );

        BeltPlacer.ValidationResult result = BeltPlacer.tryPlace(level, player, plan);
        if (!result.valid()) {
            player.displayClientMessage(
                    Component.literal(result.errorMessage().orElse("Cannot place belt here."))
                            .withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.literal("Placed " + result.requiredBelts() + " belt(s) and "
                            + result.requiredShafts() + " shaft(s).")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getItemStack().is(AllItems.BELT_CONNECTOR.get())) {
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
                    Component.literal("Easy Belt selection cleared.").withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || ModAttachments.getSelection(player).isEmpty()) {
            return;
        }
        boolean holdingBelt = player.getMainHandItem().is(AllItems.BELT_CONNECTOR.get())
                || player.getOffhandItem().is(AllItems.BELT_CONNECTOR.get());
        if (!holdingBelt) {
            clearSelection(player);
        }
    }

    public static BlockPos resolveTargetPos(Level level, BlockPos clickedPos, Direction face, BlockState clickedState) {
        if (ShaftBlock.isShaft(clickedState) || clickedState.canBeReplaced()) {
            return clickedPos;
        }
        return face != null ? clickedPos.relative(face) : clickedPos.above();
    }

    private static void clearSelection(Player player) {
        ModAttachments.setSelection(player, Optional.empty());
        if (player instanceof ServerPlayer serverPlayer) {
            SyncSelectionPayload.send(serverPlayer, Optional.empty());
        }
    }
}

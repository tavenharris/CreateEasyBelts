package com.example.createeasybelts.belt;

import com.example.createeasybelts.data.PlacementCost;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.Optional;

/**
 * Detects item-capable containers/machines at belt endpoints and resolves
 * optional auto-placed Andesite or Brass Funnels.
 */
public final class FunnelHelper {

    private FunnelHelper() {
    }

    public record FunnelPlacement(
            BlockPos funnelPos,
            Direction facing,
            boolean extracting,
            boolean beltFunnel,
            BlockPos beltEndpointPos
    ) {
    }

    /**
     * Checks if {@code clickedPos} has an item handler on {@code face} (horizontal only)
     * and returns where the funnel and belt endpoint should be placed.
     */
    public static Optional<FunnelPlacement> detectForClick(
            Level level,
            BlockPos clickedPos,
            Direction face,
            boolean isStart
    ) {
        if (face == null || !face.getAxis().isHorizontal()) {
            return Optional.empty();
        }
        if (level.getCapability(Capabilities.ItemHandler.BLOCK, clickedPos, face) == null) {
            return Optional.empty();
        }

        BlockPos adjacent = clickedPos.relative(face);
        if (!level.getBlockState(adjacent).canBeReplaced()) {
            return Optional.empty();
        }

        // Prefer a BeltFunnel directly above the belt if the block below 'adjacent' is replaceable
        BlockPos belowAdjacent = adjacent.below();
        if (level.isInWorldBounds(belowAdjacent) && level.getBlockState(belowAdjacent).canBeReplaced()) {
            return Optional.of(new FunnelPlacement(adjacent, face, isStart, true, belowAdjacent));
        }

        // Otherwise place a regular Funnel at 'adjacent' and start/end the belt 1 block further
        BlockPos further = adjacent.relative(face);
        if (level.isInWorldBounds(further) && level.getBlockState(further).canBeReplaced()) {
            return Optional.of(new FunnelPlacement(adjacent, face, isStart, false, further));
        }

        return Optional.empty();
    }

    /**
     * Picks which funnel item the player can use (Andesite Funnel preferred, then Brass Funnel).
     */
    public static Optional<Item> findAvailableFunnelItem(Player player) {
        if (player.isCreative()) {
            if (PlacementCost.countInInventory(player.getInventory(), AllBlocks.BRASS_FUNNEL.asItem()) > 0) {
                return Optional.of(AllBlocks.BRASS_FUNNEL.asItem());
            }
            if (PlacementCost.countInInventory(player.getInventory(), AllBlocks.ANDESITE_FUNNEL.asItem()) > 0) {
                return Optional.of(AllBlocks.ANDESITE_FUNNEL.asItem());
            }
            return Optional.of(AllBlocks.ANDESITE_FUNNEL.asItem());
        }

        if (PlacementCost.countInInventory(player.getInventory(), AllBlocks.ANDESITE_FUNNEL.asItem()) > 0) {
            return Optional.of(AllBlocks.ANDESITE_FUNNEL.asItem());
        }
        if (PlacementCost.countInInventory(player.getInventory(), AllBlocks.BRASS_FUNNEL.asItem()) > 0) {
            return Optional.of(AllBlocks.BRASS_FUNNEL.asItem());
        }
        return Optional.empty();
    }

    public static void placeFunnel(Level level, FunnelPlacement placement, Item funnelItem) {
        if (!level.getBlockState(placement.funnelPos()).canBeReplaced()) {
            return;
        }

        boolean brass = funnelItem == AllBlocks.BRASS_FUNNEL.asItem();
        BlockState state;
        if (placement.beltFunnel()) {
            BeltFunnelBlock block = brass ? AllBlocks.BRASS_BELT_FUNNEL.get() : AllBlocks.ANDESITE_BELT_FUNNEL.get();
            BeltFunnelBlock.Shape shape = BeltFunnelBlock.getShapeForPosition(
                    level, placement.funnelPos(), placement.facing(), placement.extracting()
            );
            state = block.defaultBlockState()
                    .setValue(BeltFunnelBlock.HORIZONTAL_FACING, placement.facing())
                    .setValue(BeltFunnelBlock.SHAPE, shape);
        } else {
            FunnelBlock block = brass ? AllBlocks.BRASS_FUNNEL.get() : AllBlocks.ANDESITE_FUNNEL.get();
            state = block.defaultBlockState()
                    .setValue(FunnelBlock.FACING, placement.facing())
                    .setValue(FunnelBlock.EXTRACTING, placement.extracting());
        }

        level.setBlock(placement.funnelPos(), state, Block.UPDATE_ALL);
    }
}

package com.example.createeasybelts.belt;

import com.example.createeasybelts.data.PlacementCost;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Validates world obstructions and player inventory, then places the shafts,
 * Create belts, and optional auto-funnels described by a {@link BeltPathPlanner.BeltPlan}.
 */
public final class BeltPlacer {

    private BeltPlacer() {
    }

    public record ValidationResult(
            boolean valid,
            int requiredShafts,
            int requiredBelts,
            int requiredFunnels,
            Optional<Item> funnelItem,
            List<PlacementCost.ItemRequirement> costs,
            Optional<String> errorMessage
    ) {
        public static ValidationResult ok(
                int requiredShafts,
                int requiredBelts,
                int requiredFunnels,
                Optional<Item> funnelItem,
                List<PlacementCost.ItemRequirement> costs
        ) {
            return new ValidationResult(true, requiredShafts, requiredBelts, requiredFunnels, funnelItem, costs, Optional.empty());
        }

        public static ValidationResult fail(String message, List<PlacementCost.ItemRequirement> costs) {
            return new ValidationResult(false, 0, 0, 0, Optional.empty(), costs, Optional.of(message));
        }

        public static ValidationResult fail(String message) {
            return fail(message, List.of());
        }
    }

    public static ValidationResult validate(Level level, Player player, BeltPathPlanner.BeltPlan plan) {
        return validate(level, player, plan, List.of());
    }

    public static ValidationResult validate(
            Level level,
            Player player,
            BeltPathPlanner.BeltPlan plan,
            List<FunnelHelper.FunnelPlacement> funnels
    ) {
        if (!plan.isValid()) {
            return ValidationResult.fail(plan.errorMessage().orElse("Invalid belt path."));
        }

        Set<BlockPos> shaftsToPlace = new HashSet<>();

        for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
            for (BlockPos pos : segment.blocks()) {
                if (!level.isInWorldBounds(pos)) {
                    return ValidationResult.fail("Belt path goes outside world bounds.");
                }

                BlockState state = level.getBlockState(pos);
                boolean isEndpoint = pos.equals(segment.from()) || pos.equals(segment.to());

                if (isEndpoint) {
                    if (ShaftBlock.isShaft(state)) {
                        if (state.getValue(ShaftBlock.AXIS) != segment.shaftAxis()) {
                            return ValidationResult.fail("Existing shaft has the wrong orientation.");
                        }
                    } else if (state.canBeReplaced()) {
                        shaftsToPlace.add(pos);
                    } else {
                        return ValidationResult.fail("Path is obstructed at " + pos.toShortString() + ".");
                    }
                } else if (!state.canBeReplaced()) {
                    return ValidationResult.fail("Path is obstructed at " + pos.toShortString() + ".");
                }
            }
        }

        int requiredShafts = shaftsToPlace.size();
        int requiredBelts = plan.segments().size();
        boolean creative = player.isCreative();

        int availableShafts = PlacementCost.countInInventory(player.getInventory(), AllBlocks.SHAFT.asItem());
        int availableBelts = PlacementCost.countInInventory(player.getInventory(), AllItems.BELT_CONNECTOR.get());

        // Count funnels only if player has funnels available (funnels are optional convenience)
        Optional<Item> funnelItem = funnels.isEmpty() ? Optional.empty() : FunnelHelper.findAvailableFunnelItem(player);
        int availableFunnels = funnelItem.map(item -> PlacementCost.countInInventory(player.getInventory(), item)).orElse(0);
        int funnelsToPlace = funnelItem.isPresent()
                ? (creative ? funnels.size() : Math.min(funnels.size(), availableFunnels))
                : 0;

        List<PlacementCost.ItemRequirement> costs = new ArrayList<>();
        costs.add(new PlacementCost.ItemRequirement(AllBlocks.SHAFT.asItem(), requiredShafts, availableShafts, creative));
        costs.add(new PlacementCost.ItemRequirement(AllItems.BELT_CONNECTOR.get(), requiredBelts, availableBelts, creative));
        if (funnelsToPlace > 0 && funnelItem.isPresent()) {
            costs.add(new PlacementCost.ItemRequirement(funnelItem.get(), funnelsToPlace, availableFunnels, creative));
        }

        if (!creative && (availableShafts < requiredShafts || availableBelts < requiredBelts)) {
            return ValidationResult.fail(
                    "Need " + requiredShafts + " Shaft(s) and " + requiredBelts + " Belt(s).",
                    costs
            );
        }

        return ValidationResult.ok(requiredShafts, requiredBelts, funnelsToPlace, funnelItem, List.copyOf(costs));
    }

    public static ValidationResult tryPlace(
            Level level,
            Player player,
            BeltPathPlanner.BeltPlan plan,
            List<FunnelHelper.FunnelPlacement> funnels
    ) {
        ValidationResult validation = validate(level, player, plan, funnels);
        if (!validation.valid()) {
            return validation;
        }

        for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
            placeShaftIfNeeded(level, segment.from(), segment);
            placeShaftIfNeeded(level, segment.to(), segment);
        }

        for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
            if (!BeltConnectorItem.canConnect(level, segment.from(), segment.to())) {
                return ValidationResult.fail("Create rejected belt connection between "
                        + segment.from().toShortString() + " and " + segment.to().toShortString() + ".");
            }
            BeltConnectorItem.createBelts(level, segment.from(), segment.to());
        }

        if (validation.funnelItem().isPresent() && validation.requiredFunnels() > 0) {
            Item item = validation.funnelItem().get();
            for (int i = 0; i < validation.requiredFunnels(); i++) {
                FunnelHelper.placeFunnel(level, funnels.get(i), item);
            }
            if (!player.isCreative()) {
                PlacementCost.consumeFromInventory(player.getInventory(), item, validation.requiredFunnels());
            }
        }

        if (!player.isCreative()) {
            PlacementCost.consumeFromInventory(player.getInventory(), AllBlocks.SHAFT.asItem(), validation.requiredShafts());
            PlacementCost.consumeFromInventory(player.getInventory(), AllItems.BELT_CONNECTOR.get(), validation.requiredBelts());
        }

        BlockPos endPos = plan.segments().get(plan.segments().size() - 1).to();
        SoundType sound = AllBlocks.BELT.getDefaultState().getSoundType(level, endPos, player);
        level.playSound(null, endPos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);

        return validation;
    }

    private static void placeShaftIfNeeded(Level level, BlockPos pos, BeltPathPlanner.BeltSegment segment) {
        BlockState existing = level.getBlockState(pos);
        if (ShaftBlock.isShaft(existing)) {
            return;
        }
        BlockState shaftState = AllBlocks.SHAFT.getDefaultState()
                .setValue(ShaftBlock.AXIS, segment.shaftAxis());
        level.setBlock(pos, shaftState, Block.UPDATE_ALL);
    }
}

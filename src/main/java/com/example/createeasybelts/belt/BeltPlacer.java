package com.example.createeasybelts.belt;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Validates world obstructions and player inventory, then places the shafts
 * and Create belts described by a {@link BeltPathPlanner.BeltPlan}.
 */
public final class BeltPlacer {

    private BeltPlacer() {
    }

    public record ValidationResult(
            boolean valid,
            int requiredShafts,
            int requiredBelts,
            Optional<String> errorMessage
    ) {
        public static ValidationResult ok(int requiredShafts, int requiredBelts) {
            return new ValidationResult(true, requiredShafts, requiredBelts, Optional.empty());
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, 0, 0, Optional.of(message));
        }
    }

    public static ValidationResult validate(Level level, Player player, BeltPathPlanner.BeltPlan plan) {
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

        if (!player.isCreative()) {
            int availableShafts = countItem(player.getInventory(), AllBlocks.SHAFT.asItem());
            int availableBelts = countItem(player.getInventory(), AllItems.BELT_CONNECTOR.get());
            if (availableShafts < requiredShafts || availableBelts < requiredBelts) {
                return ValidationResult.fail(
                        "Need " + requiredShafts + " Shaft(s) and " + requiredBelts + " Belt(s)."
                );
            }
        }

        return ValidationResult.ok(requiredShafts, requiredBelts);
    }

    public static ValidationResult tryPlace(Level level, Player player, BeltPathPlanner.BeltPlan plan) {
        ValidationResult validation = validate(level, player, plan);
        if (!validation.valid()) {
            return validation;
        }

        // 1. Place all required shafts first
        for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
            placeShaftIfNeeded(level, segment.from(), segment);
            placeShaftIfNeeded(level, segment.to(), segment);
        }

        // 2. Connect each segment with Create's BeltConnectorItem.createBelts
        for (BeltPathPlanner.BeltSegment segment : plan.segments()) {
            if (!BeltConnectorItem.canConnect(level, segment.from(), segment.to())) {
                return ValidationResult.fail("Create rejected belt connection between "
                        + segment.from().toShortString() + " and " + segment.to().toShortString() + ".");
            }
            BeltConnectorItem.createBelts(level, segment.from(), segment.to());
        }

        // 3. Consume items in Survival
        if (!player.isCreative()) {
            consumeItem(player.getInventory(), AllBlocks.SHAFT.asItem(), validation.requiredShafts());
            consumeItem(player.getInventory(), AllItems.BELT_CONNECTOR.get(), validation.requiredBelts());
        }

        // 4. Play placement sound at the end position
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

    private static int countItem(Inventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void consumeItem(Inventory inventory, Item item, int amount) {
        int remaining = amount;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
    }
}

package com.example.createeasybelts.pipe;

import com.example.createeasybelts.data.PlacementCost;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Validates and places 2-click Create Fluid Pipe runs with optional Mechanical Pumps.
 */
public final class PipePlacer {

    private PipePlacer() {
    }

    public record ValidationResult(
            boolean valid,
            int requiredPipes,
            int requiredPumps,
            Map<BlockPos, Direction> pumpPositions,
            List<PlacementCost.ItemRequirement> costs,
            Optional<String> errorMessage
    ) {
        public static ValidationResult ok(
                int requiredPipes,
                int requiredPumps,
                Map<BlockPos, Direction> pumpPositions,
                List<PlacementCost.ItemRequirement> costs
        ) {
            return new ValidationResult(true, requiredPipes, requiredPumps, pumpPositions, costs, Optional.empty());
        }

        public static ValidationResult fail(String message, List<PlacementCost.ItemRequirement> costs) {
            return new ValidationResult(false, 0, 0, Map.of(), costs, Optional.of(message));
        }

        public static ValidationResult fail(String message) {
            return fail(message, List.of());
        }
    }

    public static ValidationResult validate(Level level, Player player, PipePathPlanner.PipePlan plan) {
        if (!plan.isValid()) {
            return ValidationResult.fail(plan.errorMessage().orElse("Invalid pipe path."));
        }

        int totalToPlace = 0;
        for (BlockPos pos : plan.positions()) {
            if (!level.isInWorldBounds(pos)) {
                return ValidationResult.fail("Pipe path goes outside world bounds.");
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(AllBlocks.FLUID_PIPE.get()) || state.is(AllBlocks.MECHANICAL_PUMP.get())) {
                continue;
            }
            if (!state.canBeReplaced()) {
                return ValidationResult.fail("Path is obstructed at " + pos.toShortString() + ".");
            }
            totalToPlace++;
        }

        boolean creative = player.isCreative();
        int availablePumps = PlacementCost.countInInventory(player.getInventory(), AllBlocks.MECHANICAL_PUMP.asItem());
        int availablePipes = PlacementCost.countInInventory(player.getInventory(), AllBlocks.FLUID_PIPE.asItem());

        Map<BlockPos, Direction> pumpMap = new HashMap<>();
        int pumpsToUse = 0;
        for (PipePathPlanner.PumpSlot slot : plan.pumpSlots()) {
            if (!level.getBlockState(slot.pos()).canBeReplaced()) {
                continue;
            }
            if (availablePumps > pumpsToUse) {
                pumpMap.put(slot.pos(), slot.facing());
                pumpsToUse++;
            }
        }

        int pipesToUse = Math.max(0, totalToPlace - pumpsToUse);

        List<PlacementCost.ItemRequirement> costs = new ArrayList<>();
        costs.add(new PlacementCost.ItemRequirement(AllBlocks.FLUID_PIPE.asItem(), pipesToUse, availablePipes, creative));
        if (pumpsToUse > 0) {
            costs.add(new PlacementCost.ItemRequirement(AllBlocks.MECHANICAL_PUMP.asItem(), pumpsToUse, availablePumps, creative));
        }

        if (!creative && (availablePipes < pipesToUse || availablePumps < pumpsToUse)) {
            return ValidationResult.fail("Need " + pipesToUse + " Pipe(s).", costs);
        }

        return ValidationResult.ok(pipesToUse, pumpsToUse, Map.copyOf(pumpMap), costs);
    }

    public static ValidationResult tryPlace(Level level, Player player, PipePathPlanner.PipePlan plan) {
        ValidationResult validation = validate(level, player, plan);
        if (!validation.valid()) {
            return validation;
        }

        FluidPipeBlock pipeBlock = AllBlocks.FLUID_PIPE.get();
        BlockState defaultPipe = pipeBlock.defaultBlockState();
        BlockState defaultPump = AllBlocks.MECHANICAL_PUMP.getDefaultState();

        for (BlockPos pos : plan.positions()) {
            if (!level.getBlockState(pos).canBeReplaced()) {
                continue;
            }
            Direction pumpFacing = validation.pumpPositions().get(pos);
            if (pumpFacing != null) {
                level.setBlock(pos, defaultPump.setValue(PumpBlock.FACING, pumpFacing), Block.UPDATE_ALL);
            } else {
                level.setBlock(pos, defaultPipe, Block.UPDATE_ALL);
            }
        }

        // Update pipe connections now that all neighbors are placed
        for (int i = 0; i < plan.positions().size(); i++) {
            BlockPos pos = plan.positions().get(i);
            BlockState state = level.getBlockState(pos);
            if (state.is(pipeBlock)) {
                Direction flowDir = i + 1 < plan.positions().size()
                        ? directionBetween(pos, plan.positions().get(i + 1))
                        : (i > 0 ? directionBetween(plan.positions().get(i - 1), pos) : Direction.NORTH);
                BlockState updated = pipeBlock.updateBlockState(state, flowDir, null, level, pos);
                if (updated != state) {
                    level.setBlock(pos, updated, Block.UPDATE_ALL);
                }
            }
        }

        if (!player.isCreative()) {
            PlacementCost.consumeFromInventory(player.getInventory(), AllBlocks.FLUID_PIPE.asItem(), validation.requiredPipes());
            PlacementCost.consumeFromInventory(player.getInventory(), AllBlocks.MECHANICAL_PUMP.asItem(), validation.requiredPumps());
        }

        BlockPos endPos = plan.positions().get(plan.positions().size() - 1);
        SoundType sound = defaultPipe.getSoundType(level, endPos, player);
        level.playSound(null, endPos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);

        return validation;
    }

    private static Direction directionBetween(BlockPos a, BlockPos b) {
        Direction dir = Direction.fromDelta(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ());
        return dir != null ? dir : Direction.NORTH;
    }
}

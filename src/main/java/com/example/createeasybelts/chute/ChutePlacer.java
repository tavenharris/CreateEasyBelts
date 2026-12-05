package com.example.createeasybelts.chute;

import com.example.createeasybelts.data.PlacementCost;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Plans, validates, and places vertical stacks of Create Chutes in two clicks.
 */
public final class ChutePlacer {

    private ChutePlacer() {
    }

    public record ChutePlan(List<BlockPos> positions, Optional<String> errorMessage) {
        public boolean isValid() {
            return errorMessage.isEmpty() && !positions.isEmpty();
        }
    }

    public record ValidationResult(
            boolean valid,
            int requiredChutes,
            List<PlacementCost.ItemRequirement> costs,
            Optional<String> errorMessage
    ) {
        public static ValidationResult ok(int requiredChutes, List<PlacementCost.ItemRequirement> costs) {
            return new ValidationResult(true, requiredChutes, costs, Optional.empty());
        }

        public static ValidationResult fail(String message, List<PlacementCost.ItemRequirement> costs) {
            return new ValidationResult(false, 0, costs, Optional.of(message));
        }

        public static ValidationResult fail(String message) {
            return fail(message, List.of());
        }
    }

    public static ChutePlan plan(BlockPos start, BlockPos end) {
        if (start.equals(end)) {
            return new ChutePlan(List.of(), Optional.of("Start and end positions cannot be the same."));
        }
        if (start.getX() != end.getX() || start.getZ() != end.getZ()) {
            return new ChutePlan(List.of(), Optional.of("Chute stacks must be vertical (same X and Z)."));
        }

        int minY = Math.min(start.getY(), end.getY());
        int maxY = Math.max(start.getY(), end.getY());
        List<BlockPos> positions = new ArrayList<>(maxY - minY + 1);
        for (int y = minY; y <= maxY; y++) {
            positions.add(new BlockPos(start.getX(), y, start.getZ()));
        }
        return new ChutePlan(List.copyOf(positions), Optional.empty());
    }

    public static ValidationResult validate(Level level, Player player, ChutePlan plan) {
        if (!plan.isValid()) {
            return ValidationResult.fail(plan.errorMessage().orElse("Invalid chute stack."));
        }

        int needed = 0;
        for (BlockPos pos : plan.positions()) {
            if (!level.isInWorldBounds(pos)) {
                return ValidationResult.fail("Chute stack goes outside world bounds.");
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(AllBlocks.CHUTE.get())) {
                continue;
            }
            if (!state.canBeReplaced()) {
                return ValidationResult.fail("Path is obstructed at " + pos.toShortString() + ".");
            }
            needed++;
        }

        boolean creative = player.isCreative();
        int available = PlacementCost.countInInventory(player.getInventory(), AllBlocks.CHUTE.asItem());
        List<PlacementCost.ItemRequirement> costs = List.of(
                new PlacementCost.ItemRequirement(AllBlocks.CHUTE.asItem(), needed, available, creative)
        );

        if (!creative && available < needed) {
            return ValidationResult.fail("Need " + needed + " Chute(s).", costs);
        }

        return ValidationResult.ok(needed, costs);
    }

    public static ValidationResult tryPlace(Level level, Player player, ChutePlan plan) {
        ValidationResult validation = validate(level, player, plan);
        if (!validation.valid()) {
            return validation;
        }

        BlockState chuteState = AllBlocks.CHUTE.getDefaultState();
        for (BlockPos pos : plan.positions()) {
            if (!level.getBlockState(pos).is(AllBlocks.CHUTE.get())) {
                level.setBlock(pos, chuteState, Block.UPDATE_ALL);
            }
        }

        if (!player.isCreative()) {
            PlacementCost.consumeFromInventory(player.getInventory(), AllBlocks.CHUTE.asItem(), validation.requiredChutes());
        }

        BlockPos endPos = plan.positions().get(plan.positions().size() - 1);
        SoundType sound = chuteState.getSoundType(level, endPos, player);
        level.playSound(null, endPos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);

        return validation;
    }
}

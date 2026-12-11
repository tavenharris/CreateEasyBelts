package com.example.createeasybuilding.zoop;

import com.example.createeasybuilding.data.PlacementCost;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Validates and places 2D 10x10 Zoop floors/walls using either a single block
 * or a weighted palette from hotbar slots 1..8, pulling from inventory + nearby Toolboxes.
 */
public final class ZoopPlacer {

    private ZoopPlacer() {
    }

    public record ValidationResult(
            boolean valid,
            int totalBlocks,
            Map<BlockPos, Item> blockAssignments,
            Map<Item, Integer> itemCounts,
            List<PlacementCost.ItemRequirement> costs,
            Optional<String> errorMessage
    ) {
        public static ValidationResult ok(
                int totalBlocks,
                Map<BlockPos, Item> assignments,
                Map<Item, Integer> counts,
                List<PlacementCost.ItemRequirement> costs
        ) {
            return new ValidationResult(true, totalBlocks, assignments, counts, costs, Optional.empty());
        }

        public static ValidationResult fail(String message, List<PlacementCost.ItemRequirement> costs) {
            return new ValidationResult(false, 0, Map.of(), Map.of(), costs, Optional.of(message));
        }
    }

    public static boolean isSupportedBuildingBlock(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        if (stack.is(AllItems.BELT_CONNECTOR.get())
                || stack.is(AllBlocks.CHUTE.asItem())
                || stack.is(AllBlocks.FLUID_PIPE.asItem())
                || blockItem instanceof BedItem) {
            return false;
        }
        Block block = blockItem.getBlock();
        return !(block instanceof KineticBlock)
                && !(block instanceof EntityBlock)
                && !(block instanceof DoorBlock)
                && !(block instanceof DoublePlantBlock);
    }

    public static List<Item> resolvePalette(Player player, ItemStack heldStack, boolean paletteMode) {
        if (!paletteMode) {
            return isSupportedBuildingBlock(heldStack) ? List.of(heldStack.getItem()) : List.of();
        }
        List<Item> palette = new ArrayList<>(8);
        Inventory inv = player.getInventory();
        for (int i = 0; i < 8; i++) {
            ItemStack slotStack = inv.getItem(i);
            if (isSupportedBuildingBlock(slotStack)) {
                palette.add(slotStack.getItem());
            }
        }
        if (palette.isEmpty() && isSupportedBuildingBlock(heldStack)) {
            palette.add(heldStack.getItem());
        }
        return List.copyOf(palette);
    }

    public static ValidationResult validate(
            Level level,
            Player player,
            ZoopPlanner.ZoopPlan plan,
            List<Item> palette,
            long paletteSeed
    ) {
        if (palette.isEmpty()) {
            return ValidationResult.fail("Hold a building block to zoop.", List.of());
        }

        Map<BlockPos, Item> assignments = new LinkedHashMap<>();
        Map<Item, Integer> counts = new LinkedHashMap<>();

        for (BlockPos pos : plan.positions()) {
            if (!level.isInWorldBounds(pos)) {
                return ValidationResult.fail("Zoop goes outside world bounds.", List.of());
            }
            BlockState existing = level.getBlockState(pos);
            if (!existing.canBeReplaced()) {
                continue;
            }
            int idx = ZoopPlanner.pickPaletteIndex(pos, paletteSeed, palette.size());
            Item chosen = palette.get(idx);
            assignments.put(pos, chosen);
            counts.merge(chosen, 1, Integer::sum);
        }

        if (assignments.isEmpty()) {
            return ValidationResult.fail("All target blocks are already occupied.", List.of());
        }

        boolean creative = player.isCreative();
        List<PlacementCost.ItemRequirement> costs = new ArrayList<>(counts.size());
        boolean allSatisfied = true;

        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            Item item = entry.getKey();
            int required = entry.getValue();
            int available = PlacementCost.countAvailable(player, item);
            PlacementCost.ItemRequirement req = new PlacementCost.ItemRequirement(item, required, available, creative);
            costs.add(req);
            if (!req.isSatisfied()) {
                allSatisfied = false;
            }
        }

        if (!allSatisfied) {
            return ValidationResult.fail("Missing required blocks.", List.copyOf(costs));
        }

        return ValidationResult.ok(assignments.size(), Map.copyOf(assignments), Map.copyOf(counts), List.copyOf(costs));
    }

    public static ValidationResult tryPlace(
            Level level,
            Player player,
            ZoopPlanner.ZoopPlan plan,
            Direction clickedFace,
            List<Item> palette,
            long paletteSeed
    ) {
        ValidationResult validation = validate(level, player, plan, palette, paletteSeed);
        if (!validation.valid()) {
            return validation;
        }

        BlockState lastPlacedState = null;
        BlockPos lastPlacedPos = null;

        for (Map.Entry<BlockPos, Item> entry : validation.blockAssignments().entrySet()) {
            BlockPos pos = entry.getKey();
            if (!(entry.getValue() instanceof BlockItem blockItem)) {
                continue;
            }
            BlockPlaceContext ctx = new BlockPlaceContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new ItemStack(blockItem),
                    new BlockHitResult(Vec3.atCenterOf(pos), clickedFace, pos, false)
            );
            BlockState placeState = blockItem.getBlock().getStateForPlacement(ctx);
            if (placeState == null) {
                placeState = blockItem.getBlock().defaultBlockState();
            }
            level.setBlock(pos, placeState, Block.UPDATE_ALL);
            lastPlacedState = placeState;
            lastPlacedPos = pos;
        }

        if (!player.isCreative()) {
            for (Map.Entry<Item, Integer> entry : validation.itemCounts().entrySet()) {
                PlacementCost.consumeAvailable(player, entry.getKey(), entry.getValue());
            }
        }

        if (lastPlacedState != null && lastPlacedPos != null) {
            SoundType sound = lastPlacedState.getSoundType(level, lastPlacedPos, player);
            level.playSound(null, lastPlacedPos, sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        }

        return validation;
    }
}

package com.example.createeasybuilding.toolbox;

import com.simibubi.create.content.equipment.toolbox.ToolboxBlockEntity;
import com.simibubi.create.content.equipment.toolbox.ToolboxHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper for inspecting and pulling items from nearby Create Toolboxes
 * within {@link ToolboxHandler#getMaxRange(Player)}.
 */
public final class ToolboxHelper {

    public static final int COMPARTMENTS = 8;

    private ToolboxHelper() {
    }

    public static List<ToolboxBlockEntity> getNearbyToolboxes(Level level, Player player) {
        if (level == null || player == null) {
            return List.of();
        }
        return ToolboxHandler.getNearest(level, player, 8);
    }

    /**
     * Returns the representative item stack in compartment {@code 0..7} of a toolbox.
     */
    public static ItemStack getCompartmentItem(Level level, ToolboxBlockEntity toolbox, int compartment) {
        if (compartment < 0 || compartment >= COMPARTMENTS) {
            return ItemStack.EMPTY;
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, toolbox.getBlockPos(), null);
        if (handler == null || handler.getSlots() < COMPARTMENTS) {
            return ItemStack.EMPTY;
        }
        int perCompartment = Math.max(1, handler.getSlots() / COMPARTMENTS);
        int start = compartment * perCompartment;
        int end = Math.min(handler.getSlots(), start + perCompartment);
        for (int i = start; i < end; i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static List<ItemStack> getAllCompartmentItems(Level level, ToolboxBlockEntity toolbox) {
        List<ItemStack> result = new ArrayList<>(COMPARTMENTS);
        for (int c = 0; c < COMPARTMENTS; c++) {
            result.add(getCompartmentItem(level, toolbox, c));
        }
        return result;
    }

    public static int countInNearbyToolboxes(Player player, Item item) {
        Level level = player.level();
        int total = 0;
        for (ToolboxBlockEntity toolbox : getNearbyToolboxes(level, player)) {
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, toolbox.getBlockPos(), null);
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    public static int consumeFromNearbyToolboxes(Player player, Item item, int amount) {
        Level level = player.level();
        int remaining = amount;
        for (ToolboxBlockEntity toolbox : getNearbyToolboxes(level, player)) {
            if (remaining <= 0) {
                break;
            }
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, toolbox.getBlockPos(), null);
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getSlots() && remaining > 0; i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (stack.is(item)) {
                    ItemStack extracted = handler.extractItem(i, remaining, false);
                    remaining -= extracted.getCount();
                }
            }
            toolbox.setChanged();
        }
        return amount - remaining;
    }
}

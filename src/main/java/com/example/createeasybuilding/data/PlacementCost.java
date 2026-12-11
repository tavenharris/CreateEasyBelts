package com.example.createeasybuilding.data;

import com.example.createeasybuilding.toolbox.ToolboxHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Shared item requirement model and inventory + Toolbox extraction helpers.
 */
public final class PlacementCost {

    private PlacementCost() {
    }

    public record ItemRequirement(Item item, int required, int available, boolean creative) {
        public boolean isSatisfied() {
            return creative || available >= required;
        }
    }

    public static int countInInventory(Inventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public static int countAvailable(Player player, Item item) {
        return countInInventory(player.getInventory(), item)
                + ToolboxHelper.countInNearbyToolboxes(player, item);
    }

    public static void consumeFromInventory(Inventory inventory, Item item, int amount) {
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

    public static void consumeAvailable(Player player, Item item, int amount) {
        Inventory inventory = player.getInventory();
        int before = countInInventory(inventory, item);
        int fromInv = Math.min(before, amount);
        if (fromInv > 0) {
            consumeFromInventory(inventory, item, fromInv);
        }
        int remaining = amount - fromInv;
        if (remaining > 0) {
            ToolboxHelper.consumeFromNearbyToolboxes(player, item, remaining);
        }
    }
}

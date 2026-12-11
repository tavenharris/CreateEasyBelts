package com.example.createeasybuilding.network;

import com.example.createeasybuilding.CreateEasyBuilding;
import com.example.createeasybuilding.toolbox.ToolboxHelper;
import com.simibubi.create.content.equipment.toolbox.ToolboxBlockEntity;
import com.simibubi.create.content.equipment.toolbox.ToolboxEquipPacket;
import com.simibubi.create.content.equipment.toolbox.ToolboxHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serverbound packet that equips all 8 compartments of a selected Create Toolbox
 * into hotbar slots 1..8 (indices 0..7) safely.
 */
public record LoadToolboxHotbarPayload(BlockPos toolboxPos) implements CustomPacketPayload {

    public static final Type<LoadToolboxHotbarPayload> TYPE =
            new Type<>(CreateEasyBuilding.asResource("load_toolbox_hotbar"));

    public static final StreamCodec<ByteBuf, LoadToolboxHotbarPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            LoadToolboxHotbarPayload::toolboxPos,
            LoadToolboxHotbarPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendToServer(BlockPos toolboxPos) {
        PacketDistributor.sendToServer(new LoadToolboxHotbarPayload(toolboxPos));
    }

    public static void handleServer(LoadToolboxHotbarPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Level level = player.level();
            BlockPos pos = payload.toolboxPos();
            double maxRange = ToolboxHandler.getMaxRange(player);
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > maxRange * maxRange) {
                return;
            }
            if (!(level.getBlockEntity(pos) instanceof ToolboxBlockEntity toolbox)) {
                return;
            }

            Inventory inv = player.getInventory();
            int equipped = 0;

            for (int slot = 0; slot < ToolboxHelper.COMPARTMENTS; slot++) {
                // Return any existing toolbox-linked item in this hotbar slot first
                ToolboxHandler.unequip(player, slot, false);

                ItemStack current = inv.getItem(slot);
                if (!current.isEmpty()) {
                    if (!moveToMainInventory(inv, current)) {
                        continue;
                    }
                    inv.setItem(slot, ItemStack.EMPTY);
                }

                int compartment = (slot + 1) % ToolboxHelper.COMPARTMENTS;
                ItemStack compartmentItem = ToolboxHelper.getCompartmentItem(level, toolbox, compartment);
                if (!compartmentItem.isEmpty()) {
                    new ToolboxEquipPacket(pos, compartment, slot).handle(player);
                    equipped++;
                }
            }

            ToolboxHandler.syncData(player);
            player.inventoryMenu.broadcastChanges();

            Component name = toolbox.hasCustomName()
                    ? toolbox.getCustomName()
                    : toolbox.getBlockState().getBlock().getName();
            player.displayClientMessage(
                    Component.literal("Loaded " + equipped + " slot(s) from ")
                            .withStyle(ChatFormatting.GREEN)
                            .append(name.copy().withStyle(ChatFormatting.GOLD)),
                    true
            );
        });
    }

    private static boolean moveToMainInventory(Inventory inv, ItemStack stack) {
        // Try merging with existing main-inventory stacks (slots 9..35) first
        for (int i = 9; i < 36 && !stack.isEmpty(); i++) {
            ItemStack existing = inv.getItem(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space > 0) {
                    int move = Math.min(space, stack.getCount());
                    existing.grow(move);
                    stack.shrink(move);
                }
            }
        }
        if (stack.isEmpty()) {
            return true;
        }
        // Then try empty main-inventory slots (9..35)
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, stack.copy());
                stack.setCount(0);
                return true;
            }
        }
        return false;
    }
}

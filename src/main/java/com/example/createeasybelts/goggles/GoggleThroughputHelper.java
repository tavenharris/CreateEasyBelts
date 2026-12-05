package com.example.createeasybelts.goggles;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Locale;

/**
 * Formats live items/min, belt capacity, saturation, and tunnel split rates
 * for Create's Engineer's Goggles tooltip.
 */
public final class GoggleThroughputHelper {

    private GoggleThroughputHelper() {
    }

    public static void appendBeltTooltip(BeltBlockEntity belt, List<Component> tooltip) {
        BeltBlockEntity controller = belt.getControllerBE();
        if (controller == null) {
            return;
        }

        float rpm = Math.abs(controller.getSpeed());
        double capacity = ThroughputCalculator.beltStacksPerMinuteFromMovement(controller.getBeltMovementSpeed());
        int itemCount = controller.getInventory() != null
                ? controller.getInventory().getTransportedItems().size()
                : 0;
        double loadPct = ThroughputCalculator.beltSaturationPercent(itemCount, controller.beltLength);

        String prefix = tooltip.isEmpty() ? "    " : "";
        tooltip.add(Component.literal(prefix + "Belt Throughput:").withStyle(ChatFormatting.GRAY));
        if (rpm <= 0.001f) {
            tooltip.add(Component.literal("  Stopped (0 RPM)").withStyle(ChatFormatting.RED));
            return;
        }

        tooltip.add(Component.literal("  Capacity: ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(formatRate(capacity) + " stacks/min")
                        .withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" (" + formatRpm(rpm) + " RPM)")
                        .withStyle(ChatFormatting.DARK_GRAY)));

        ChatFormatting loadColor = loadPct >= 85.0
                ? ChatFormatting.RED
                : (loadPct >= 50.0 ? ChatFormatting.GOLD : ChatFormatting.GREEN);

        tooltip.add(Component.literal("  Load: ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(String.format(Locale.ROOT, "%.0f%%", loadPct))
                        .withStyle(loadColor))
                .append(Component.literal(" (" + itemCount + "/" + controller.beltLength + " slots)")
                        .withStyle(ChatFormatting.DARK_GRAY)));

        if (loadPct >= 85.0) {
            tooltip.add(Component.literal("  Near capacity — split or increase RPM")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    public static void appendTunnelTooltip(BeltTunnelBlockEntity tunnel, List<Component> tooltip) {
        Level level = tunnel.getLevel();
        if (level == null) {
            return;
        }
        BlockPos below = tunnel.getBlockPos().below();
        if (!(level.getBlockEntity(below) instanceof BeltBlockEntity belt)) {
            return;
        }
        BeltBlockEntity controller = belt.getControllerBE();
        if (controller == null) {
            return;
        }

        double capacity = ThroughputCalculator.beltStacksPerMinuteFromMovement(controller.getBeltMovementSpeed());
        int lanes = Math.max(1, tunnel.sides.size());
        double perLane = capacity / lanes;

        String prefix = tooltip.isEmpty() ? "    " : "";
        tooltip.add(Component.literal(prefix + "Tunnel Balance:").withStyle(ChatFormatting.GRAY));
        if (capacity <= 0.001) {
            tooltip.add(Component.literal("  Stopped (0 RPM)").withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.literal("  Outputs: ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(lanes + " lanes")
                        .withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" (~" + formatRate(perLane) + " stacks/min each)")
                        .withStyle(ChatFormatting.AQUA)));
    }

    public static void appendFunnelTooltip(FunnelBlockEntity funnel, List<Component> tooltip) {
        Level level = funnel.getLevel();
        if (level == null) {
            return;
        }
        var state = funnel.getBlockState();
        boolean extracting = state.hasProperty(FunnelBlock.EXTRACTING) && state.getValue(FunnelBlock.EXTRACTING);
        String prefix = tooltip.isEmpty() ? "    " : "";
        tooltip.add(Component.literal(prefix + "Funnel:")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("  Mode: ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(extracting ? "Extracting" : "Inserting")
                        .withStyle(ChatFormatting.GOLD)));

        BlockPos below = funnel.getBlockPos().below();
        if (level.getBlockEntity(below) instanceof BeltBlockEntity belt) {
            appendBeltTooltip(belt, tooltip);
        }
    }

    public static void appendMachineTooltip(BlockEntity be, List<Component> tooltip) {
        if (be instanceof MillstoneBlockEntity mill) {
            addRateLine(tooltip, "Millstone",
                    ThroughputCalculator.cycleRatePerMinute(mill.getSpeed(), ThroughputCalculator.DEFAULT_MILLSTONE_DURATION),
                    mill.getSpeed(), "items/min");
        } else if (be instanceof MechanicalPressBlockEntity press) {
            addRateLine(tooltip, "Press",
                    ThroughputCalculator.pressOpsPerMinute(press.getSpeed()),
                    press.getSpeed(), "ops/min");
        } else if (be instanceof MechanicalMixerBlockEntity mixer) {
            addRateLine(tooltip, "Mixer",
                    ThroughputCalculator.cycleRatePerMinute(mixer.getSpeed(), ThroughputCalculator.DEFAULT_MIXER_DURATION),
                    mixer.getSpeed(), "ops/min");
        } else if (be instanceof CrushingWheelBlockEntity crusherWheel) {
            addRateLine(tooltip, "Crushing",
                    ThroughputCalculator.crushingOpsPerMinute(crusherWheel.getSpeed(), ThroughputCalculator.DEFAULT_CRUSHING_DURATION),
                    crusherWheel.getSpeed(), "items/min");
        } else if (be instanceof CrushingWheelControllerBlockEntity crusher) {
            if (crusher.crushingspeed > 0.001f) {
                double ticksPerOp = Math.ceil(ThroughputCalculator.DEFAULT_CRUSHING_DURATION / crusher.crushingspeed);
                addRateLine(tooltip, "Crushing", 1200.0 / Math.max(1.0, ticksPerOp), crusher.crushingspeed, "items/min");
            }
        } else if (be instanceof SawBlockEntity saw) {
            addRateLine(tooltip, "Saw",
                    ThroughputCalculator.cycleRatePerMinute(saw.getSpeed(), ThroughputCalculator.DEFAULT_SAW_DURATION),
                    saw.getSpeed(), "items/min");
        } else if (be instanceof EncasedFanBlockEntity fan) {
            float rpm = Math.abs(fan.getSpeed());
            if (rpm > 0.001f) {
                tooltip.add(Component.literal("  Bulk Rate: ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal("8.0 ops/min (up to 16/op)")
                                .withStyle(ChatFormatting.AQUA)));
            }
        }
    }

    private static void addRateLine(
            List<Component> tooltip,
            String label,
            double ratePerMinute,
            float speed,
            String unit
    ) {
        float rpm = Math.abs(speed);
        if (rpm <= 0.001f) {
            return;
        }
        tooltip.add(Component.literal("  " + label + " Rate: ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(formatRate(ratePerMinute) + " " + unit)
                        .withStyle(ChatFormatting.AQUA)));
    }

    private static String formatRate(double rate) {
        return String.format(Locale.ROOT, "%.1f", rate);
    }

    private static String formatRpm(float rpm) {
        return rpm == (int) rpm
                ? String.valueOf((int) rpm)
                : String.format(Locale.ROOT, "%.1f", rpm);
    }
}

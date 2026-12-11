package com.example.createeasybuilding.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure geometry planner for 2-click Create Fluid Pipe runs (straight, 2D L-turn, or 3D multi-turn),
 * identifying straight-line positions every 16 blocks for optional Mechanical Pumps.
 */
public final class PipePathPlanner {

    public static final int PUMP_INTERVAL = 16;

    private PipePathPlanner() {
    }

    public record PumpSlot(BlockPos pos, Direction facing) {
    }

    public record PipePlan(
            List<BlockPos> positions,
            List<PumpSlot> pumpSlots,
            Optional<String> errorMessage
    ) {
        public boolean isValid() {
            return errorMessage.isEmpty() && !positions.isEmpty();
        }

        public static PipePlan valid(List<BlockPos> positions, List<PumpSlot> pumpSlots) {
            return new PipePlan(List.copyOf(positions), List.copyOf(pumpSlots), Optional.empty());
        }

        public static PipePlan invalid(String message) {
            return new PipePlan(List.of(), List.of(), Optional.of(message));
        }
    }

    public static PipePlan plan(BlockPos start, BlockPos end, Direction preferredDir) {
        if (start.equals(end)) {
            return PipePlan.invalid("Start and end positions cannot be the same.");
        }

        List<BlockPos> positions = new ArrayList<>();
        positions.add(start);
        BlockPos cursor = start;

        boolean xFirst = preferredDir.getAxis() == Direction.Axis.X;
        if (xFirst) {
            cursor = appendAxis(positions, cursor, end.getX() - cursor.getX(), 0, 0);
            cursor = appendAxis(positions, cursor, 0, 0, end.getZ() - cursor.getZ());
        } else {
            cursor = appendAxis(positions, cursor, 0, 0, end.getZ() - cursor.getZ());
            cursor = appendAxis(positions, cursor, end.getX() - cursor.getX(), 0, 0);
        }
        appendAxis(positions, cursor, 0, end.getY() - cursor.getY(), 0);

        List<PumpSlot> pumpSlots = findPumpSlots(positions);
        return PipePlan.valid(positions, pumpSlots);
    }

    private static BlockPos appendAxis(List<BlockPos> out, BlockPos cursor, int dx, int dy, int dz) {
        int stepX = Integer.signum(dx);
        int stepY = Integer.signum(dy);
        int stepZ = Integer.signum(dz);
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));

        for (int i = 1; i <= steps; i++) {
            cursor = cursor.offset(stepX, stepY, stepZ);
            out.add(cursor);
        }
        return cursor;
    }

    private static List<PumpSlot> findPumpSlots(List<BlockPos> positions) {
        List<PumpSlot> slots = new ArrayList<>();
        int sinceLastPump = 0;

        for (int i = 1; i < positions.size() - 1; i++) {
            sinceLastPump++;
            if (sinceLastPump < PUMP_INTERVAL) {
                continue;
            }

            BlockPos prev = positions.get(i - 1);
            BlockPos curr = positions.get(i);
            BlockPos next = positions.get(i + 1);

            int dx1 = curr.getX() - prev.getX();
            int dy1 = curr.getY() - prev.getY();
            int dz1 = curr.getZ() - prev.getZ();

            int dx2 = next.getX() - curr.getX();
            int dy2 = next.getY() - curr.getY();
            int dz2 = next.getZ() - curr.getZ();

            // Only place pumps on straight segments, never on corners
            if (dx1 == dx2 && dy1 == dy2 && dz1 == dz2) {
                Direction facing = Direction.fromDelta(dx1, dy1, dz1);
                if (facing != null) {
                    slots.add(new PumpSlot(curr, facing));
                    sinceLastPump = 0;
                }
            }
        }
        return slots;
    }
}

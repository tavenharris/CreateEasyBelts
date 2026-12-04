package com.example.createeasybelts.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure geometry planner that computes straight, 45-degree sloped, slope+straight,
 * 90-degree turning, and 3D sloped-turn Create belt paths between a start and end BlockPos.
 */
public final class BeltPathPlanner {

    private BeltPathPlanner() {
    }

    public record BeltSegment(
            BlockPos from,
            BlockPos to,
            Direction.Axis shaftAxis,
            List<BlockPos> blocks
    ) {
    }

    public record BeltPlan(
            List<BeltSegment> segments,
            Optional<String> errorMessage
    ) {
        public boolean isValid() {
            return errorMessage.isEmpty() && !segments.isEmpty();
        }

        public static BeltPlan valid(List<BeltSegment> segments) {
            return new BeltPlan(List.copyOf(segments), Optional.empty());
        }

        public static BeltPlan invalid(String message) {
            return new BeltPlan(List.of(), Optional.of(message));
        }
    }

    /**
     * Plans 1 to 3 belt segments from {@code start} to {@code end}.
     * Supports straight horizontal belts, 45-degree slopes, slope-then-straight transitions,
     * 90-degree L-turns (with Belt 2 occupying the corner), and 3D sloped turns.
     */
    public static BeltPlan plan(BlockPos start, BlockPos end, Direction preferredDir, int maxBeltLength) {
        if (start.equals(end)) {
            return BeltPlan.invalid("Start and end positions cannot be the same.");
        }

        int dx = end.getX() - start.getX();
        int dy = end.getY() - start.getY();
        int dz = end.getZ() - start.getZ();

        if (dx == 0 && dz == 0) {
            return BeltPlan.invalid("Purely vertical belts are not supported.");
        }

        // Single horizontal axis (straight, 45-degree slope, or slope + straight)
        if (dx == 0 || dz == 0) {
            return planSingleAxis(start, end, dx, dy, dz, maxBeltLength);
        }

        // 90-degree L-turn on same Y level
        if (dy == 0) {
            return planTurn(start, end, dx, dz, preferredDir, maxBeltLength);
        }

        // 3D sloped turn (slope + optional straight + 90-degree turn)
        return planSlopedTurn(start, end, dx, dy, dz, preferredDir, maxBeltLength);
    }

    private static BeltPlan planSingleAxis(BlockPos start, BlockPos end, int dx, int dy, int dz, int maxBeltLength) {
        int horizontalSpan = Math.max(Math.abs(dx), Math.abs(dz));
        int absDy = Math.abs(dy);
        Direction.Axis shaftAxis = dx != 0 ? Direction.Axis.Z : Direction.Axis.X;

        // Pure horizontal or pure 45-degree slope
        if (absDy == 0 || absDy == horizontalSpan) {
            int blockCount = horizontalSpan + 1;
            if (blockCount > maxBeltLength) {
                return BeltPlan.invalid("Belt exceeds maximum length of " + maxBeltLength + " blocks.");
            }
            return BeltPlan.valid(List.of(buildSegment(start, end, shaftAxis)));
        }

        if (absDy > horizontalSpan) {
            return BeltPlan.invalid("Slope is steeper than 45 degrees.");
        }

        // Slope up/down first, then straight horizontal belt to end
        int straightBlocks = horizontalSpan - absDy;
        if (straightBlocks < 2) {
            return BeltPlan.invalid("Need at least 2 horizontal blocks after the slope.");
        }

        int slopeBlocks = absDy + 1;
        if (slopeBlocks > maxBeltLength || straightBlocks > maxBeltLength) {
            return BeltPlan.invalid("Belt segment exceeds maximum length of " + maxBeltLength + " blocks.");
        }

        int stepX = Integer.signum(dx);
        int stepZ = Integer.signum(dz);

        BlockPos slopeEnd = start.offset(stepX * absDy, dy, stepZ * absDy);
        BlockPos straightStart = slopeEnd.offset(stepX, 0, stepZ);

        BeltSegment slopeSeg = buildSegment(start, slopeEnd, shaftAxis);
        BeltSegment straightSeg = buildSegment(straightStart, end, shaftAxis);
        return BeltPlan.valid(List.of(slopeSeg, straightSeg));
    }

    private static BeltPlan planTurn(
            BlockPos start,
            BlockPos end,
            int dx,
            int dz,
            Direction preferredDir,
            int maxBeltLength
    ) {
        int absDx = Math.abs(dx);
        int absDz = Math.abs(dz);

        boolean xFirstValid = absDx >= 2 && absDx <= maxBeltLength && (absDz + 1) <= maxBeltLength;
        boolean zFirstValid = absDz >= 2 && absDz <= maxBeltLength && (absDx + 1) <= maxBeltLength;

        if (!xFirstValid && !zFirstValid) {
            if (absDx == 1 && absDz == 1) {
                return BeltPlan.invalid("Turn requires at least 2 blocks along one axis.");
            }
            return BeltPlan.invalid("Belt segment exceeds maximum length of " + maxBeltLength + " blocks.");
        }

        boolean useXFirst = (xFirstValid && zFirstValid)
                ? preferredDir.getAxis() == Direction.Axis.X
                : xFirstValid;

        if (useXFirst) {
            BlockPos corner = new BlockPos(end.getX(), start.getY(), start.getZ());
            BlockPos belt1End = corner.offset(-Integer.signum(dx), 0, 0);
            BeltSegment leg1 = buildSegment(start, belt1End, Direction.Axis.Z);
            BeltSegment leg2 = buildSegment(corner, end, Direction.Axis.X);
            return BeltPlan.valid(List.of(leg1, leg2));
        } else {
            BlockPos corner = new BlockPos(start.getX(), start.getY(), end.getZ());
            BlockPos belt1End = corner.offset(0, 0, -Integer.signum(dz));
            BeltSegment leg1 = buildSegment(start, belt1End, Direction.Axis.X);
            BeltSegment leg2 = buildSegment(corner, end, Direction.Axis.Z);
            return BeltPlan.valid(List.of(leg1, leg2));
        }
    }

    private static BeltPlan planSlopedTurn(
            BlockPos start,
            BlockPos end,
            int dx,
            int dy,
            int dz,
            Direction preferredDir,
            int maxBeltLength
    ) {
        int absDx = Math.abs(dx);
        int absDy = Math.abs(dy);
        int absDz = Math.abs(dz);

        List<BeltSegment> xFirst = buildSlopedTurnCandidate(start, end, dx, dy, dz, true, maxBeltLength);
        List<BeltSegment> zFirst = buildSlopedTurnCandidate(start, end, dx, dy, dz, false, maxBeltLength);

        if (xFirst == null && zFirst == null) {
            if (absDy > Math.max(absDx, absDz)) {
                return BeltPlan.invalid("Slope is steeper than 45 degrees.");
            }
            return BeltPlan.invalid("Cannot fit a valid sloped turn within length limits.");
        }

        boolean useXFirst = (xFirst != null && zFirst != null)
                ? preferredDir.getAxis() == Direction.Axis.X
                : xFirst != null;

        return BeltPlan.valid(useXFirst ? xFirst : zFirst);
    }

    private static List<BeltSegment> buildSlopedTurnCandidate(
            BlockPos start,
            BlockPos end,
            int dx,
            int dy,
            int dz,
            boolean xFirst,
            int maxBeltLength
    ) {
        int absDy = Math.abs(dy);
        int firstSpan = xFirst ? Math.abs(dx) : Math.abs(dz);
        int secondSpan = xFirst ? Math.abs(dz) : Math.abs(dx);

        // First leg needs either:
        // - firstSpan == absDy + 1 (slope ends 1 block before corner)
        // - firstSpan >= absDy + 3 (slope + >=2-block horizontal belt ending 1 before corner)
        if (firstSpan < absDy + 1 || firstSpan == absDy + 2) {
            return null;
        }

        int slopeBlocks = absDy + 1;
        int straightBlocks = firstSpan - absDy - 1;
        int turnBlocks = secondSpan + 1;

        if (slopeBlocks > maxBeltLength || straightBlocks > maxBeltLength || turnBlocks > maxBeltLength) {
            return null;
        }

        int stepX = xFirst ? Integer.signum(dx) : 0;
        int stepZ = xFirst ? 0 : Integer.signum(dz);
        Direction.Axis firstAxis = xFirst ? Direction.Axis.Z : Direction.Axis.X;
        Direction.Axis secondAxis = xFirst ? Direction.Axis.X : Direction.Axis.Z;

        BlockPos slopeEnd = start.offset(stepX * absDy, dy, stepZ * absDy);
        BlockPos corner = xFirst
                ? new BlockPos(end.getX(), end.getY(), start.getZ())
                : new BlockPos(start.getX(), end.getY(), end.getZ());

        List<BeltSegment> segments = new ArrayList<>(3);
        segments.add(buildSegment(start, slopeEnd, firstAxis));

        if (straightBlocks >= 2) {
            BlockPos straightStart = slopeEnd.offset(stepX, 0, stepZ);
            BlockPos straightEnd = corner.offset(-stepX, 0, -stepZ);
            segments.add(buildSegment(straightStart, straightEnd, firstAxis));
        }

        segments.add(buildSegment(corner, end, secondAxis));
        return segments;
    }

    private static BeltSegment buildSegment(BlockPos from, BlockPos to, Direction.Axis shaftAxis) {
        int stepX = Integer.signum(to.getX() - from.getX());
        int stepY = Integer.signum(to.getY() - from.getY());
        int stepZ = Integer.signum(to.getZ() - from.getZ());
        int steps = Math.max(Math.abs(to.getX() - from.getX()),
                Math.max(Math.abs(to.getY() - from.getY()), Math.abs(to.getZ() - from.getZ())));

        List<BlockPos> blocks = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            blocks.add(from.offset(stepX * i, stepY * i, stepZ * i));
        }
        return new BeltSegment(from, to, shaftAxis, List.copyOf(blocks));
    }
}

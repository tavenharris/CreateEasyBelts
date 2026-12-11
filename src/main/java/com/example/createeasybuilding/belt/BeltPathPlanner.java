package com.example.createeasybuilding.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure geometry planner that computes straight, 45-degree sloped, slope+straight,
 * 90-degree turning, and 3D sloped-turn Create belt paths—automatically chaining
 * segments when a leg exceeds {@code maxBeltLength}.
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
     * Plans 1 or more chained belt segments from {@code start} to {@code end}.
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

        int safeMax = Math.max(2, maxBeltLength);

        if (dx == 0 || dz == 0) {
            return planSingleAxis(start, end, dx, dy, dz, safeMax);
        }

        if (dy == 0) {
            return planTurn(start, end, dx, dz, preferredDir, safeMax);
        }

        return planSlopedTurn(start, end, dx, dy, dz, preferredDir, safeMax);
    }

    private static BeltPlan planSingleAxis(BlockPos start, BlockPos end, int dx, int dy, int dz, int maxBeltLength) {
        int horizontalSpan = Math.max(Math.abs(dx), Math.abs(dz));
        int absDy = Math.abs(dy);
        Direction.Axis shaftAxis = dx != 0 ? Direction.Axis.Z : Direction.Axis.X;

        if (absDy == 0 || absDy == horizontalSpan) {
            List<BeltSegment> segments = new ArrayList<>();
            appendChainedSegments(segments, start, end, shaftAxis, maxBeltLength);
            return BeltPlan.valid(segments);
        }

        if (absDy > horizontalSpan) {
            return BeltPlan.invalid("Slope is steeper than 45 degrees.");
        }

        int straightBlocks = horizontalSpan - absDy;
        if (straightBlocks < 2) {
            return BeltPlan.invalid("Need at least 2 horizontal blocks after the slope.");
        }

        int stepX = Integer.signum(dx);
        int stepZ = Integer.signum(dz);

        BlockPos slopeEnd = start.offset(stepX * absDy, dy, stepZ * absDy);
        BlockPos straightStart = slopeEnd.offset(stepX, 0, stepZ);

        List<BeltSegment> segments = new ArrayList<>();
        appendChainedSegments(segments, start, slopeEnd, shaftAxis, maxBeltLength);
        appendChainedSegments(segments, straightStart, end, shaftAxis, maxBeltLength);
        return BeltPlan.valid(segments);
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

        boolean xFirstValid = absDx >= 2;
        boolean zFirstValid = absDz >= 2;

        if (!xFirstValid && !zFirstValid) {
            return BeltPlan.invalid("Turn requires at least 2 blocks along one axis.");
        }

        boolean useXFirst = (xFirstValid && zFirstValid)
                ? preferredDir.getAxis() == Direction.Axis.X
                : xFirstValid;

        List<BeltSegment> segments = new ArrayList<>();
        if (useXFirst) {
            BlockPos corner = new BlockPos(end.getX(), start.getY(), start.getZ());
            BlockPos belt1End = corner.offset(-Integer.signum(dx), 0, 0);
            appendChainedSegments(segments, start, belt1End, Direction.Axis.Z, maxBeltLength);
            appendChainedSegments(segments, corner, end, Direction.Axis.X, maxBeltLength);
        } else {
            BlockPos corner = new BlockPos(start.getX(), start.getY(), end.getZ());
            BlockPos belt1End = corner.offset(0, 0, -Integer.signum(dz));
            appendChainedSegments(segments, start, belt1End, Direction.Axis.X, maxBeltLength);
            appendChainedSegments(segments, corner, end, Direction.Axis.Z, maxBeltLength);
        }
        return BeltPlan.valid(segments);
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
            return BeltPlan.invalid("Cannot fit a valid sloped turn here.");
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

        if (firstSpan < absDy + 1 || firstSpan == absDy + 2) {
            return null;
        }

        int straightBlocks = firstSpan - absDy - 1;
        int stepX = xFirst ? Integer.signum(dx) : 0;
        int stepZ = xFirst ? 0 : Integer.signum(dz);
        Direction.Axis firstAxis = xFirst ? Direction.Axis.Z : Direction.Axis.X;
        Direction.Axis secondAxis = xFirst ? Direction.Axis.X : Direction.Axis.Z;

        BlockPos slopeEnd = start.offset(stepX * absDy, dy, stepZ * absDy);
        BlockPos corner = xFirst
                ? new BlockPos(end.getX(), end.getY(), start.getZ())
                : new BlockPos(start.getX(), end.getY(), end.getZ());

        List<BeltSegment> segments = new ArrayList<>();
        appendChainedSegments(segments, start, slopeEnd, firstAxis, maxBeltLength);

        if (straightBlocks >= 2) {
            BlockPos straightStart = slopeEnd.offset(stepX, 0, stepZ);
            BlockPos straightEnd = corner.offset(-stepX, 0, -stepZ);
            appendChainedSegments(segments, straightStart, straightEnd, firstAxis, maxBeltLength);
        }

        appendChainedSegments(segments, corner, end, secondAxis, maxBeltLength);
        return segments;
    }

    /**
     * Splits a straight or 45-degree sloped span into chained segments of at most
     * {@code maxBeltLength} blocks each, ensuring every segment has at least 2 blocks.
     */
    private static void appendChainedSegments(
            List<BeltSegment> out,
            BlockPos from,
            BlockPos to,
            Direction.Axis shaftAxis,
            int maxBeltLength
    ) {
        int stepX = Integer.signum(to.getX() - from.getX());
        int stepY = Integer.signum(to.getY() - from.getY());
        int stepZ = Integer.signum(to.getZ() - from.getZ());
        int totalBlocks = Math.max(Math.abs(to.getX() - from.getX()),
                Math.max(Math.abs(to.getY() - from.getY()), Math.abs(to.getZ() - from.getZ()))) + 1;

        int offset = 0;
        while (offset < totalBlocks) {
            int remaining = totalBlocks - offset;
            int chunkBlocks = Math.min(remaining, maxBeltLength);
            if (remaining > maxBeltLength && remaining - maxBeltLength == 1 && maxBeltLength >= 3) {
                chunkBlocks = maxBeltLength - 1;
            }

            BlockPos chunkFrom = from.offset(stepX * offset, stepY * offset, stepZ * offset);
            int endOffset = offset + chunkBlocks - 1;
            BlockPos chunkTo = from.offset(stepX * endOffset, stepY * endOffset, stepZ * endOffset);
            out.add(buildSegment(chunkFrom, chunkTo, shaftAxis));
            offset += chunkBlocks;
        }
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

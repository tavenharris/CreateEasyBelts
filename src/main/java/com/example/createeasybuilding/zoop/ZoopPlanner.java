package com.example.createeasybuilding.zoop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry planner for 2D plane Zooping (floors, ceilings, and vertical walls)
 * clamped up to 10x10 blocks using the player's look ray and start face.
 */
public final class ZoopPlanner {

    public static final int MAX_EXTENT = 10;

    private ZoopPlanner() {
    }

    public enum ZoopPlane {
        XZ_FLOOR,
        XY_WALL,
        ZY_WALL
    }

    public record ZoopPlan(
            ZoopPlane plane,
            BlockPos startPos,
            BlockPos endPos,
            int width,
            int height,
            List<BlockPos> positions
    ) {
    }

    /**
     * Chooses the 2D plane based on the starting clicked face, where the player
     * is standing/facing, and whether the player is aiming upward for a wall.
     */
    public static ZoopPlane resolvePlane(
            Direction clickedFace,
            Direction playerHorizontalFacing,
            Vec3 eyePos,
            Vec3 lookVec,
            BlockPos startPos
    ) {
        if (clickedFace == Direction.NORTH || clickedFace == Direction.SOUTH) {
            return ZoopPlane.XY_WALL;
        }
        if (clickedFace == Direction.EAST || clickedFace == Direction.WEST) {
            return ZoopPlane.ZY_WALL;
        }

        // Clicked UP or DOWN: floor/ceiling when looking level or down, vertical wall when looking up
        ZoopPlane wallPlane = playerHorizontalFacing.getAxis() == Direction.Axis.Z
                ? ZoopPlane.XY_WALL
                : ZoopPlane.ZY_WALL;

        double planeY = startPos.getY() + 0.5;
        if (Math.abs(lookVec.y) > 1e-4) {
            double tFloor = (planeY - eyePos.y) / lookVec.y;
            if (tFloor > 0.0 && tFloor <= 48.0 && lookVec.y <= 0.12) {
                return ZoopPlane.XZ_FLOOR;
            }
        } else if (Math.abs(eyePos.y - planeY) < 2.5) {
            return ZoopPlane.XZ_FLOOR;
        }

        return lookVec.y > 0.12 ? wallPlane : ZoopPlane.XZ_FLOOR;
    }

    public static ZoopPlan planFromLook(
            BlockPos startPos,
            Direction clickedFace,
            Direction playerHorizontalFacing,
            Vec3 eyePos,
            Vec3 lookVec
    ) {
        ZoopPlane plane = resolvePlane(clickedFace, playerHorizontalFacing, eyePos, lookVec, startPos);
        BlockPos endPos = raycastPlaneCorner(eyePos, lookVec, startPos, plane, MAX_EXTENT);
        return buildPlan(plane, startPos, endPos);
    }

    public static BlockPos raycastPlaneCorner(
            Vec3 eyePos,
            Vec3 lookVec,
            BlockPos startPos,
            ZoopPlane plane,
            int maxExtent
    ) {
        double planeCoord;
        double eyeN;
        double lookN;
        switch (plane) {
            case XZ_FLOOR -> {
                planeCoord = startPos.getY() + 0.5;
                eyeN = eyePos.y;
                lookN = lookVec.y;
            }
            case XY_WALL -> {
                planeCoord = startPos.getZ() + 0.5;
                eyeN = eyePos.z;
                lookN = lookVec.z;
            }
            case ZY_WALL -> {
                planeCoord = startPos.getX() + 0.5;
                eyeN = eyePos.x;
                lookN = lookVec.x;
            }
            default -> throw new IllegalStateException();
        }

        double t;
        if (Math.abs(lookN) < 1e-4) {
            t = 10.0;
        } else {
            t = (planeCoord - eyeN) / lookN;
            if (t <= 0.0) {
                t = 10.0;
            }
        }
        t = Math.max(0.5, Math.min(48.0, t));

        Vec3 hit = eyePos.add(lookVec.scale(t));
        int hitX = (int) Math.floor(hit.x);
        int hitY = (int) Math.floor(hit.y);
        int hitZ = (int) Math.floor(hit.z);

        int maxDelta = Math.max(0, maxExtent - 1);
        return switch (plane) {
            case XZ_FLOOR -> new BlockPos(
                    startPos.getX() + clampDelta(hitX - startPos.getX(), maxDelta),
                    startPos.getY(),
                    startPos.getZ() + clampDelta(hitZ - startPos.getZ(), maxDelta)
            );
            case XY_WALL -> new BlockPos(
                    startPos.getX() + clampDelta(hitX - startPos.getX(), maxDelta),
                    startPos.getY() + clampDelta(hitY - startPos.getY(), maxDelta),
                    startPos.getZ()
            );
            case ZY_WALL -> new BlockPos(
                    startPos.getX(),
                    startPos.getY() + clampDelta(hitY - startPos.getY(), maxDelta),
                    startPos.getZ() + clampDelta(hitZ - startPos.getZ(), maxDelta)
            );
        };
    }

    public static ZoopPlan buildPlan(ZoopPlane plane, BlockPos startPos, BlockPos endPos) {
        int minX = Math.min(startPos.getX(), endPos.getX());
        int maxX = Math.max(startPos.getX(), endPos.getX());
        int minY = Math.min(startPos.getY(), endPos.getY());
        int maxY = Math.max(startPos.getY(), endPos.getY());
        int minZ = Math.min(startPos.getZ(), endPos.getZ());
        int maxZ = Math.max(startPos.getZ(), endPos.getZ());

        List<BlockPos> positions = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }

        int width = switch (plane) {
            case XZ_FLOOR, XY_WALL -> (maxX - minX) + 1;
            case ZY_WALL -> (maxZ - minZ) + 1;
        };
        int height = switch (plane) {
            case XZ_FLOOR -> (maxZ - minZ) + 1;
            case XY_WALL, ZY_WALL -> (maxY - minY) + 1;
        };

        return new ZoopPlan(plane, startPos, endPos, width, height, List.copyOf(positions));
    }

    /**
     * Deterministically picks a well-mixed random palette index for a block position
     * using SplitMix64 avalanche on the high bits so no repeating stripes appear.
     */
    public static int pickPaletteIndex(BlockPos pos, long seed, int paletteSize) {
        if (paletteSize <= 1) {
            return 0;
        }
        long z = seed
                + pos.getX() * 0x9E3779B97F4A7C15L
                + pos.getY() * 0xBF58476D1CE4E5B9L
                + pos.getZ() * 0x94D049BB133111EBL;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        long highBits = Integer.toUnsignedLong((int) (z >>> 32));
        return (int) (highBits % paletteSize);
    }

    private static int clampDelta(int delta, int maxDelta) {
        return Math.max(-maxDelta, Math.min(maxDelta, delta));
    }
}

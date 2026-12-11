package com.example.createeasybuilding.zoop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ZoopPlannerTest {

    @Test
    void horizontalFloorClampsAtTenByTen() {
        ZoopPlanner.ZoopPlan plan = ZoopPlanner.buildPlan(
                ZoopPlanner.ZoopPlane.XZ_FLOOR,
                new BlockPos(0, 64, 0),
                ZoopPlanner.raycastPlaneCorner(
                        new Vec3(0.5, 70.0, 0.5),
                        new Vec3(0.8, -0.2, 0.8).normalize(),
                        new BlockPos(0, 64, 0),
                        ZoopPlanner.ZoopPlane.XZ_FLOOR,
                        ZoopPlanner.MAX_EXTENT
                )
        );

        assertTrue(plan.width() <= 10);
        assertTrue(plan.height() <= 10);
        assertEquals(plan.width() * plan.height(), plan.positions().size());
        for (BlockPos pos : plan.positions()) {
            assertEquals(64, pos.getY());
        }
    }

    @Test
    void verticalWallFromSideFaceFiveBySix() {
        ZoopPlanner.ZoopPlane plane = ZoopPlanner.resolvePlane(
                Direction.SOUTH,
                Direction.NORTH,
                new Vec3(2.5, 65.6, 5.0),
                new Vec3(0.0, 0.0, -1.0),
                new BlockPos(0, 64, 0)
        );
        assertEquals(ZoopPlanner.ZoopPlane.XY_WALL, plane);

        ZoopPlanner.ZoopPlan plan = ZoopPlanner.buildPlan(
                plane,
                new BlockPos(0, 64, 0),
                new BlockPos(4, 69, 0)
        );
        assertEquals(5, plan.width());
        assertEquals(6, plan.height());
        assertEquals(30, plan.positions().size());
        for (BlockPos pos : plan.positions()) {
            assertEquals(0, pos.getZ());
        }
    }

    @Test
    void clickingGroundAndLookingUpSelectsVerticalWall() {
        ZoopPlanner.ZoopPlane plane = ZoopPlanner.resolvePlane(
                Direction.UP,
                Direction.EAST,
                new Vec3(-4.0, 65.6, 0.5),
                new Vec3(0.8, 0.6, 0.0).normalize(),
                new BlockPos(0, 64, 0)
        );
        assertEquals(ZoopPlanner.ZoopPlane.ZY_WALL, plane);
    }

    @Test
    void paletteIndexIsDeterministicAndWithinBounds() {
        BlockPos pos = new BlockPos(3, 66, -2);
        int a = ZoopPlanner.pickPaletteIndex(pos, 123456789L, 4);
        int b = ZoopPlanner.pickPaletteIndex(pos, 123456789L, 4);
        assertEquals(a, b);
        assertTrue(a >= 0 && a < 4);
    }

    @Test
    void paletteIndexProducesVariedDistributionWithoutIdenticalRows() {
        int[] counts = new int[4];
        String firstRow = "";
        String secondRow = "";
        for (int y = 64; y < 74; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < 10; x++) {
                int idx = ZoopPlanner.pickPaletteIndex(new BlockPos(x, y, 0), 987654321L, 4);
                counts[idx]++;
                row.append(idx);
            }
            if (y == 64) firstRow = row.toString();
            if (y == 65) secondRow = row.toString();
        }
        assertNotEquals(firstRow, secondRow);
        for (int c : counts) {
            assertTrue(c >= 10, "Each palette entry should appear roughly ~25 times in 100 blocks, got " + c);
        }
    }
}

package com.example.createeasybuilding.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PipePathPlannerTest {

    @Test
    void straightPipeWithPumpEverySixteenBlocks() {
        // 0..34 inclusive = 35 blocks -> pump at index 16 (x=16) and index 32 (x=32)
        PipePathPlanner.PipePlan plan = PipePathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(34, 64, 0),
                Direction.EAST
        );

        assertTrue(plan.isValid());
        assertEquals(35, plan.positions().size());
        assertEquals(2, plan.pumpSlots().size());
        assertEquals(new BlockPos(16, 64, 0), plan.pumpSlots().get(0).pos());
        assertEquals(Direction.EAST, plan.pumpSlots().get(0).facing());
        assertEquals(new BlockPos(32, 64, 0), plan.pumpSlots().get(1).pos());
    }

    @Test
    void threeDimensionalRouteAndPumpSkipsCorner() {
        // X (0..16), Z (0..5), Y (64..68) -> index 16 is the X->Z corner, so pump shifts to straight index 17
        PipePathPlanner.PipePlan plan = PipePathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(16, 68, 5),
                Direction.EAST
        );

        assertTrue(plan.isValid());
        assertEquals(1 + 16 + 5 + 4, plan.positions().size());
        assertEquals(1, plan.pumpSlots().size());
        assertEquals(new BlockPos(16, 64, 1), plan.pumpSlots().get(0).pos());
        assertEquals(Direction.SOUTH, plan.pumpSlots().get(0).facing());
    }
}

package com.example.createeasybuilding.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BeltPathPlannerTest {

    @Test
    void straightHorizontalBeltAlongX() {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(4, 64, 0),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(1, plan.segments().size());
        BeltPathPlanner.BeltSegment seg = plan.segments().get(0);
        assertEquals(new BlockPos(0, 64, 0), seg.from());
        assertEquals(new BlockPos(4, 64, 0), seg.to());
        assertEquals(Direction.Axis.Z, seg.shaftAxis());
        assertEquals(5, seg.blocks().size());
    }

    @Test
    void sloped45DegreeBeltAlongZ() {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(0, 67, 3),
                Direction.SOUTH,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(1, plan.segments().size());
        BeltPathPlanner.BeltSegment seg = plan.segments().get(0);
        assertEquals(Direction.Axis.X, seg.shaftAxis());
        assertEquals(4, seg.blocks().size());
    }

    @Test
    void steepSlopeIsRejected() {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(2, 68, 0),
                Direction.EAST,
                20
        );

        assertFalse(plan.isValid());
        assertTrue(plan.errorMessage().isPresent());
    }

    @Test
    void turnXFirstPlacesSecondBeltAtCorner() {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(5, 64, 4),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());

        BeltPathPlanner.BeltSegment leg1 = plan.segments().get(0);
        BeltPathPlanner.BeltSegment leg2 = plan.segments().get(1);

        // Belt 1 stops 1 block before corner (5, 64, 0) -> at (4, 64, 0)
        assertEquals(new BlockPos(0, 64, 0), leg1.from());
        assertEquals(new BlockPos(4, 64, 0), leg1.to());
        assertEquals(Direction.Axis.Z, leg1.shaftAxis());

        // Belt 2 occupies the corner (5, 64, 0) and runs to end (5, 64, 4)
        assertEquals(new BlockPos(5, 64, 0), leg2.from());
        assertEquals(new BlockPos(5, 64, 4), leg2.to());
        assertEquals(Direction.Axis.X, leg2.shaftAxis());
    }

    @Test
    void turnAutoFlipsWhenPreferredFirstLegHasDeltaOne() {
        // dx = 1, dz = 3, preferred = EAST (X-first would make leg 1 only 1 block long)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(1, 64, 3),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());

        BeltPathPlanner.BeltSegment leg1 = plan.segments().get(0);
        BeltPathPlanner.BeltSegment leg2 = plan.segments().get(1);

        // Auto-flipped to Z-first: leg 1 is (0,64,0) -> (0,64,2), leg 2 is corner (0,64,3) -> (1,64,3)
        assertEquals(new BlockPos(0, 64, 0), leg1.from());
        assertEquals(new BlockPos(0, 64, 2), leg1.to());
        assertEquals(new BlockPos(0, 64, 3), leg2.from());
        assertEquals(new BlockPos(1, 64, 3), leg2.to());
    }

    @Test
    void turnWithBothDeltasOneIsRejected() {
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(1, 64, 1),
                Direction.EAST,
                20
        );

        assertFalse(plan.isValid());
    }

    @Test
    void longStraightBeltChainsIntoMultipleSegments() {
        // 0..44 inclusive = 45 blocks -> 20 + 20 + 5
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(44, 64, 0),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(3, plan.segments().size());
        assertEquals(20, plan.segments().get(0).blocks().size());
        assertEquals(20, plan.segments().get(1).blocks().size());
        assertEquals(5, plan.segments().get(2).blocks().size());
        assertEquals(new BlockPos(19, 64, 0), plan.segments().get(0).to());
        assertEquals(new BlockPos(20, 64, 0), plan.segments().get(1).from());
        assertEquals(new BlockPos(40, 64, 0), plan.segments().get(2).from());
        assertEquals(new BlockPos(44, 64, 0), plan.segments().get(2).to());
    }

    @Test
    void chainingAvoidsSingleBlockRemainder() {
        // 0..20 inclusive = 21 blocks with max 20 -> 19 + 2 (never 20 + 1)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(20, 64, 0),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());
        assertEquals(19, plan.segments().get(0).blocks().size());
        assertEquals(2, plan.segments().get(1).blocks().size());
        assertEquals(new BlockPos(18, 64, 0), plan.segments().get(0).to());
        assertEquals(new BlockPos(19, 64, 0), plan.segments().get(1).from());
        assertEquals(new BlockPos(20, 64, 0), plan.segments().get(1).to());
    }

    @Test
    void longSlopedBeltChainsIntoMultipleSegments() {
        // 0..24 inclusive = 25 blocks at 45 degrees -> 20 + 5
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(24, 88, 0),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());
        assertEquals(20, plan.segments().get(0).blocks().size());
        assertEquals(5, plan.segments().get(1).blocks().size());
    }

    @Test
    void longTurnChainsBothLegs() {
        // dx = 25 (leg 1: 25 blocks -> 20 + 5), dz = 24 (leg 2: 25 blocks -> 20 + 5)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(25, 64, 24),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(4, plan.segments().size());
    }

    @Test
    void slopeUpThenStraightAlongX() {
        // dx = 7, dy = +3 -> slope (0,64,0)->(3,67,0) then straight (4,67,0)->(7,67,0)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(7, 67, 0),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());

        BeltPathPlanner.BeltSegment slope = plan.segments().get(0);
        BeltPathPlanner.BeltSegment straight = plan.segments().get(1);

        assertEquals(new BlockPos(0, 64, 0), slope.from());
        assertEquals(new BlockPos(3, 67, 0), slope.to());
        assertEquals(Direction.Axis.Z, slope.shaftAxis());

        assertEquals(new BlockPos(4, 67, 0), straight.from());
        assertEquals(new BlockPos(7, 67, 0), straight.to());
        assertEquals(Direction.Axis.Z, straight.shaftAxis());
    }

    @Test
    void slopeDownThenStraightAlongZ() {
        // dz = 6, dy = -2 -> slope (0,66,0)->(0,64,2) then straight (0,64,3)->(0,64,6)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 66, 0),
                new BlockPos(0, 64, 6),
                Direction.SOUTH,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(2, plan.segments().size());

        BeltPathPlanner.BeltSegment slope = plan.segments().get(0);
        BeltPathPlanner.BeltSegment straight = plan.segments().get(1);

        assertEquals(new BlockPos(0, 66, 0), slope.from());
        assertEquals(new BlockPos(0, 64, 2), slope.to());
        assertEquals(Direction.Axis.X, slope.shaftAxis());

        assertEquals(new BlockPos(0, 64, 3), straight.from());
        assertEquals(new BlockPos(0, 64, 6), straight.to());
        assertEquals(Direction.Axis.X, straight.shaftAxis());
    }

    @Test
    void slopeWithOneBlockHorizontalRemainderIsRejected() {
        // dx = 4, dy = 3 leaves only 1 horizontal block (4,67,0), which cannot form a 2-shaft belt
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(4, 67, 0),
                Direction.EAST,
                20
        );

        assertFalse(plan.isValid());
    }

    @Test
    void slopedTurnWithThreeSegments() {
        // dx = 6, dy = 2, dz = 4, preferred EAST:
        // slope (0,64,0)->(2,66,0), straight (3,66,0)->(5,66,0), turn (6,66,0)->(6,66,4)
        BeltPathPlanner.BeltPlan plan = BeltPathPlanner.plan(
                new BlockPos(0, 64, 0),
                new BlockPos(6, 66, 4),
                Direction.EAST,
                20
        );

        assertTrue(plan.isValid());
        assertEquals(3, plan.segments().size());
        assertEquals(new BlockPos(2, 66, 0), plan.segments().get(0).to());
        assertEquals(new BlockPos(3, 66, 0), plan.segments().get(1).from());
        assertEquals(new BlockPos(5, 66, 0), plan.segments().get(1).to());
        assertEquals(new BlockPos(6, 66, 0), plan.segments().get(2).from());
        assertEquals(new BlockPos(6, 66, 4), plan.segments().get(2).to());
    }
}

package com.example.createeasybelts.goggles;

/**
 * Pure rate-calculation formulas for Create belts and kinetic machines.
 */
public final class ThroughputCalculator {

    public static final int DEFAULT_MILLSTONE_DURATION = 150;
    public static final int DEFAULT_MIXER_DURATION = 100;
    public static final int DEFAULT_SAW_DURATION = 50;
    public static final int DEFAULT_CRUSHING_DURATION = 100;

    private ThroughputCalculator() {
    }

    /**
     * Converts a Create belt's movement speed (blocks/tick) to stacks/minute
     * assuming 1 transported stack per block of belt.
     */
    public static double beltStacksPerMinuteFromMovement(float movementSpeedBlocksPerTick) {
        double abs = Math.abs(movementSpeedBlocksPerTick);
        if (abs <= 0.0001) {
            return 0.0;
        }
        return abs * 1200.0;
    }

    /**
     * Converts belt RPM to theoretical stacks/minute (|rpm| / 480 blocks/tick * 1200 ticks/min).
     */
    public static double beltStacksPerMinute(float rpm) {
        return Math.abs(rpm) * 2.5;
    }

    /**
     * Calculates belt occupancy percentage (0..100).
     */
    public static double beltSaturationPercent(int occupiedStacks, int beltLengthBlocks) {
        if (beltLengthBlocks <= 0) {
            return 0.0;
        }
        return Math.min(100.0, (occupiedStacks * 100.0) / beltLengthBlocks);
    }

    /**
     * Calculates Millstone / Saw / Mixer operations per minute using Create's
     * {@code clamp(|rpm| / 16, 1, 512)} processing speed scaling.
     */
    public static double cycleRatePerMinute(float rpm, int durationTicks) {
        float absRpm = Math.abs(rpm);
        if (absRpm <= 0.001f || durationTicks <= 0) {
            return 0.0;
        }
        int processingSpeed = Math.max(1, Math.min(512, (int) (absRpm / 16.0f)));
        int ticksPerOp = (int) Math.ceil((double) durationTicks / processingSpeed);
        return 1200.0 / Math.max(1, ticksPerOp);
    }

    /**
     * Calculates Mechanical Press operations per minute (~240-tick cycle scaled by RPM).
     */
    public static double pressOpsPerMinute(float rpm) {
        float absRpm = Math.abs(rpm);
        if (absRpm <= 0.001f) {
            return 0.0;
        }
        float step = Math.max(1.0f, Math.min(60.0f, (absRpm / 512.0f) * 240.0f));
        double ticksPerOp = Math.ceil(240.0 / step);
        return 1200.0 / Math.max(1.0, ticksPerOp);
    }

    /**
     * Calculates Crushing Wheel operations per minute.
     */
    public static double crushingOpsPerMinute(float rpm, int durationTicks) {
        float absRpm = Math.abs(rpm);
        if (absRpm <= 0.001f || durationTicks <= 0) {
            return 0.0;
        }
        double speed = Math.max(0.25, Math.min(20.0, (absRpm / 16.0) * 0.5));
        double ticksPerOp = Math.ceil(durationTicks / speed);
        return 1200.0 / Math.max(1.0, ticksPerOp);
    }
}

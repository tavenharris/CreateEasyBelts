package com.example.createeasybelts.goggles;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThroughputCalculatorTest {

    @Test
    void beltStacksPerMinuteScalesWithRpm() {
        assertEquals(0.0, ThroughputCalculator.beltStacksPerMinute(0.0f), 0.001);
        assertEquals(40.0, ThroughputCalculator.beltStacksPerMinute(16.0f), 0.001);
        assertEquals(160.0, ThroughputCalculator.beltStacksPerMinute(64.0f), 0.001);
        assertEquals(640.0, ThroughputCalculator.beltStacksPerMinute(256.0f), 0.001);
    }

    @Test
    void beltSaturationClampsToHundredPercent() {
        assertEquals(0.0, ThroughputCalculator.beltSaturationPercent(0, 10), 0.001);
        assertEquals(50.0, ThroughputCalculator.beltSaturationPercent(5, 10), 0.001);
        assertEquals(100.0, ThroughputCalculator.beltSaturationPercent(15, 10), 0.001);
    }

    @Test
    void millstoneRateScalesWithRpm() {
        assertEquals(0.0, ThroughputCalculator.cycleRatePerMinute(0.0f, 150), 0.001);
        // At 16 RPM: speed = 1 -> 150 ticks -> 1200 / 150 = 8.0 items/min
        assertEquals(8.0, ThroughputCalculator.cycleRatePerMinute(16.0f, 150), 0.001);
        // At 128 RPM: speed = 8 -> ceil(150/8) = 19 ticks -> 1200 / 19 = 63.157 items/min
        assertEquals(1200.0 / 19.0, ThroughputCalculator.cycleRatePerMinute(128.0f, 150), 0.001);
    }

    @Test
    void pressRateScalesWithRpm() {
        assertEquals(0.0, ThroughputCalculator.pressOpsPerMinute(0.0f), 0.001);
        assertTrue(ThroughputCalculator.pressOpsPerMinute(128.0f) > ThroughputCalculator.pressOpsPerMinute(32.0f));
    }
}

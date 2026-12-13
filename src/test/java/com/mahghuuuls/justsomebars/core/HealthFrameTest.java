package com.mahghuuuls.justsomebars.core;

import org.junit.jupiter.api.Test;

import static com.mahghuuuls.justsomebars.core.HealthFrame.Owner.*;
import static org.junit.jupiter.api.Assertions.*;

class HealthFrameTest {
    @Test void usesLiveValuesAndClipsOnlyGeometry() {
        assertEquals(90, PlanFixture.measure(HealthFrame.capture(BARS, 18, 20, 0).reading()).fill);
        assertEquals(45, PlanFixture.measure(HealthFrame.capture(BARS, 18, 40, 0).reading()).fill);
        assertEquals(0, PlanFixture.measure(HealthFrame.capture(BARS, 0, 20, 0).reading()).fill);
        HealthFrame excess = HealthFrame.capture(BARS, 22, 20, 0);
        assertEquals(100, PlanFixture.measure(excess.reading()).fill);
        assertEquals(22F, excess.current);
    }

    @Test void preservesNativeDisplayWhenReplacementCannotRepresentIt() {
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, 0, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, Float.NaN, 20, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, Float.POSITIVE_INFINITY, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, 20, Float.NaN));
    }

    @Test void honorsExplicitOwners() {
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(ORIGINAL, 10, 20, 0));
        assertEquals(HIDDEN, HealthFrame.capture(HIDDEN, 10, 20, 4).owner);
    }
}

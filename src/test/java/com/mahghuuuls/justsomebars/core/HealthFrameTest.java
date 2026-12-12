package com.mahghuuuls.justsomebars.core;

import org.junit.jupiter.api.Test;

import static com.mahghuuuls.justsomebars.core.HealthFrame.Owner.*;
import static org.junit.jupiter.api.Assertions.*;

class HealthFrameTest {
    @Test void usesLiveValuesAndClipsOnlyGeometry() {
        assertEquals(90, HealthFrame.capture(BARS, 18, 20, 0).fillWidth(100));
        assertEquals(45, HealthFrame.capture(BARS, 18, 40, 0).fillWidth(100));
        assertEquals(0, HealthFrame.capture(BARS, 0, 20, 0).fillWidth(100));
        HealthFrame excess = HealthFrame.capture(BARS, 22, 20, 0);
        assertEquals(100, excess.fillWidth(100));
        assertEquals(22F, excess.current);
    }

    @Test void preservesNativeDisplayWhenReplacementCannotRepresentIt() {
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, 0, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, Float.NaN, 20, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, Float.POSITIVE_INFINITY, 0));
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(BARS, 10, 20, 4));
    }

    @Test void honorsExplicitOwners() {
        assertSame(HealthFrame.ORIGINAL, HealthFrame.capture(ORIGINAL, 10, 20, 0));
        assertEquals(HIDDEN, HealthFrame.capture(HIDDEN, 10, 20, 4).owner);
    }
}

package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.SurvivalLayout.Stack;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static com.mahghuuuls.justsomebars.api.v1.Registration.Display.*;
import static com.mahghuuuls.justsomebars.core.SurvivalLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class MountMeterTest {
    private final SurvivalLayout layout = new SurvivalLayout();
    private final AtomicInteger reports = new AtomicInteger();
    private final MountMeter meter = new MountMeter(failure -> reports.incrementAndGet());
    private final HudTrace trace = new HudTrace();

    private Stack begin() { return layout.begin(39, null, false, 15, 300); }

    private void finish(Stack stack) {
        assertTrue(stack.start(39, 39, () -> 91));
        stack.finish(480, 270);
    }

    private boolean replace(Stack stack, double current, double max) {
        return meter.prepare(layout, stack, false, () -> Reading.resource(current, max), r -> 91, trace);
    }

    @Test void realMaximumAndOneRowEvenWithFoodClaim() {
        Stack normal = begin();
        normal.foodPass(false, 39);
        finish(normal);
        for (int max : new int[]{60, 80}) {
            Stack stack = layout.begin(39, "1.2.1", true, null, 300);
            assertTrue(replace(stack, max / 2, max));
            assertEquals(0.5, LabelFormat.fraction(stack.mount()));
            finish(stack);
            assertNotNull(stack.frame.box(MOUNT));
            assertNull(stack.frame.box(HUNGER));
            assertEquals(normal.frame.rightHeight(), stack.frame.rightHeight());
        }
    }

    @Test void absenceAndEarlierCancellationReserveNothing() {
        layout.spacing(Spacing.FIXED);
        Stack stack = begin();
        assertFalse(meter.prepare(layout, stack, true, () -> fail("canceled"), r -> 91, trace));
        assertEquals(HudTrace.Reason.CANCELED, trace.rows.get(MOUNT).reason);
        finish(stack);
        assertEquals(39, stack.frame.rightHeight());
        assertFalse(replace(stack, 60, 60));
        assertNull(stack.mount());
    }

    @Test void invalidDataAndMeasurementLeaveNativeIntactAndRetry() {
        assertFalse(replace(begin(), Double.NaN, 60));
        assertFalse(replace(begin(), 20, 0));
        assertFalse(replace(begin(), 20, Double.POSITIVE_INFINITY));
        assertFalse(meter.prepare(layout, begin(), false, () -> Reading.resource(1, 2),
                r -> { throw new IllegalStateException(); }, trace));
        assertEquals(HudTrace.Reason.MEASURE_FAILED, trace.rows.get(MOUNT).reason);
        assertTrue(replace(begin(), 0, 60));
        assertEquals(1, reports.get());
    }

    @Test void lateFailureReleasesNextPass() {
        assertTrue(replace(begin(), 40, 80));
        meter.draw(() -> { throw new LinkageError(); }, trace);
        assertEquals(HudTrace.Reason.DRAW_FAILED, trace.rows.get(MOUNT).reason);
        assertFalse(replace(begin(), 40, 80));
        assertTrue(replace(begin(), 80, 80));
        assertEquals(1, reports.get());
    }

    @Test void pendingDoesNotHideHeartsOrChangeProviders() {
        layout.lock(Collections.emptySet());
        assertTrue(layout.pending(MOUNT));
        assertFalse(layout.pending(HUNGER));
        assertEquals(HIDDEN, layout.owner("jass:stamina", BARS));
        assertFalse(replace(begin(), 1, 2));
        assertEquals(HudTrace.Reason.LOCKED, trace.rows.get(MOUNT).reason);
        layout.setOwner(MOUNT, HIDDEN);
        Stack s = begin();
        assertTrue(meter.prepare(layout, s, false, () -> fail("hidden"), r -> 91, trace));
        finish(s);
        assertNull(s.frame.box(MOUNT));
        layout.setOwner(MOUNT, ORIGINAL);
        assertFalse(replace(begin(), 1, 2));
    }

    @Test void unavailableHungerDoesNotBlockMountSelectionOrConsumeOriginalHeight() {
        for (com.mahghuuuls.justsomebars.api.v1.Registration.Display owner :
                java.util.Arrays.asList(HIDDEN, ORIGINAL)) {
            layout.hunger(owner);
            Stack s = begin();
            assertEquals(MOUNT, layout.nextRow(Collections.singletonList("health"), "health", false));
            s.foodPass(false, 39);
            assertTrue(s.previewMount(Reading.resource(30, 60), () -> 91));
            assertTrue(s.sample(MOUNT));
            int base = owner == ORIGINAL ? 49 : 39;
            assertTrue(s.start(39, base, () -> fail("no custom food")));
            s.finish(480, 270);
            assertEquals(base + 13, s.frame.rightHeight());
        }
    }

    @Test void mutuallyExclusiveEditorSamples() {
        Stack sample = begin();
        sample.foodPass(false, 39);
        assertTrue(sample.previewMount(Reading.resource(30, 60), () -> 91));
        finish(sample);
        assertNull(sample.frame.box(HUNGER));
        assertNotNull(sample.frame.box(MOUNT));
        Stack riding = begin();
        assertTrue(replace(riding, 30, 60));
        riding.previewFood();
        finish(riding);
        assertNull(riding.frame.box(MOUNT));
        assertNotNull(riding.frame.box(HUNGER));
    }
}

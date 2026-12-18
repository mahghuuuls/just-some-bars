package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.FoodClaim;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;
import com.mahghuuuls.justsomebars.core.SurvivalLayout.Stack;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static com.mahghuuuls.justsomebars.api.v1.Registration.Display.*;
import static com.mahghuuuls.justsomebars.core.SurvivalLayout.Spacing.*;
import static org.junit.jupiter.api.Assertions.*;

class SurvivalLayoutTest {
    private static final String STAMINA = "jass:stamina";
    private static final String MANA = "jawms:mana";
    private final SurvivalLayout layout = new SurvivalLayout();
    private long time;
    private final ProviderRegistry registry = new ProviderRegistry(() -> true, name -> null,
            (msg, cause) -> {}, () -> this, () -> time);

    private Registration add(String id, int order, boolean reserve, Reading value) {
        Entry e = new Entry(id, id, null, EnumSet.allOf(Entry.Mode.class), Entry.Mode.INSIDE,
                Entry.Side.RIGHT, order, 0xffffff, 10, true, reserve);
        return registry.accept("fixture", e, () -> value);
    }

    private static int height(Stack stack, String id) {
        HudGroups.Box box = stack.frame.box(id);
        return box == null ? -1 : 249 - box.bottom;
    }

    private Stack frame(String jafs, int height, int air) {
        registry.capture();
        Stack stack = layout.begin(39, jafs, registry.foodClaimed(), 15, air);
        stack.foodPass(jafs != null, height);
        assertTrue(stack.start(52, height, () -> 91));
        registry.place(stack, row -> PlanFixture.measure(row).outerWidth);
        stack.airPass(() -> 91);
        stack.finish(427, 240);
        assertFalse(stack.start(52, 99, () -> 91));
        registry.draw(row -> {});
        return stack;
    }

    @Test void collisionOrderSurvivesReversedRegistrationAndAirRecovery() {
        Registration b = add(MANA, 10, true, Reading.resource(30, 100));
        Registration a = add(STAMINA, 10, true, Reading.resource(40, 100));
        Stack initial = frame(null, 39, 120);
        assertEquals(39, height(initial, SurvivalLayout.HUNGER));
        assertEquals(52, height(initial, STAMINA));
        assertEquals(65, height(initial, MANA));
        assertEquals(78, height(initial, SurvivalLayout.AIR));
        assertEquals(91, initial.frame.rightHeight());
        a.release();
        b.release();
        add(STAMINA, 10, true, Reading.resource(40, 100));
        add(MANA, 10, true, Reading.resource(30, 100));
        Stack next = frame(null, 39, 300);
        assertEquals(-1, height(next, SurvivalLayout.AIR));
        assertEquals(78, next.frame.rightHeight());
        assertEquals(height(initial, STAMINA), height(next, STAMINA));
        assertEquals(height(initial, MANA), height(next, MANA));
    }

    @Test void xpPlacementFollowsReservedHiddenAndTemporarilyRevealedRows() {
        layout.hunger(HIDDEN);
        Registration stamina = add(STAMINA, 10, true, Reading.resource(100, 100));
        for (SurvivalLayout.Spacing mode : new SurvivalLayout.Spacing[]{AUTOMATIC, FIXED, COMPACT}) {
            layout.spacing(mode);
            // PlanFixture is 104 wide, so a present row blocks both center and right.
            int idle = mode == COMPACT ? 207 : 106;
            assertEquals(idle, XpLevel.DEFAULT.place(frame(null, 39, 300).frame, 427, 240, 12, 9, 1, 1, 0, 0).x);
            assertTrue(stamina.feedback().confirmedShortage(time + 1));
            assertEquals(106, XpLevel.DEFAULT.place(frame(null, 39, 300).frame, 427, 240, 12, 9, 1, 1, 0, 0).x);
            time += 1000;
            assertEquals(idle, XpLevel.DEFAULT.place(frame(null, 39, 300).frame, 427, 240, 12, 9, 1, 1, 0, 0).x);
        }
        layout.spacing(FIXED);
        stamina.release();
        // The full air row still reserves its 91 pixels until its own override releases it.
        assertEquals(308, XpLevel.DEFAULT.place(frame(null, 39, 300).frame, 427, 240, 12, 9, 1, 1, 0, 0).x);
        layout.spacing(SurvivalLayout.AIR, COMPACT);
        assertEquals(207, XpLevel.DEFAULT.place(frame(null, 39, 300).frame, 427, 240, 12, 9, 1, 1, 0, 0).x);
    }

    @Test void overridesAndTemporaryRevealsNeverRewriteTheOrder() {
        Registration a = add(STAMINA, 10, true, Reading.resource(100, 100));
        add(MANA, 20, true, Reading.resource(30, 100));
        assertEquals(65, height(frame(null, 39, 80), MANA));
        layout.spacing(COMPACT);
        assertEquals(52, height(frame(null, 39, 80), MANA));
        layout.spacing(MANA, FIXED);
        assertEquals(65, height(frame(null, 39, 80), SurvivalLayout.AIR));
        layout.spacing(STAMINA, FIXED);
        assertEquals(78, height(frame(null, 39, 80), SurvivalLayout.AIR));
        layout.spacing(STAMINA, null);
        assertTrue(a.feedback().confirmedShortage(1));
        assertEquals(78, height(frame(null, 39, 80), SurvivalLayout.AIR));
        time = 300;
        assertEquals(65, height(frame(null, 39, 80), SurvivalLayout.AIR));
        layout.spacing(FIXED);
        assertEquals(65, height(frame(null, 39, 80), MANA));
        a.release();
        assertEquals(52, height(frame(null, 39, 80), MANA));
    }

    @Test void absenceAndExplicitHidingAlwaysReleaseSpace() {
        add("test:empty", 0, true, Reading.ABSENT);
        add("test:pending", 1, true, Reading.PENDING);
        add(STAMINA, 10, false, Reading.resource(100, 100));
        add(MANA, 20, true, Reading.resource(40, 100));
        assertEquals(52, height(frame(null, 39, 1), MANA));
        layout.spacing(FIXED);
        assertEquals(65, height(frame(null, 39, 1), MANA));
        registry.configure(STAMINA, new FeedbackPolicy(HIDDEN, true, true, true, true, 1));
        assertEquals(52, height(frame(null, 39, 1), MANA));
        layout.air(ORIGINAL);
        assertEquals(-1, height(frame(null, 39, 1), SurvivalLayout.AIR));
    }

    @Test void signalAndLegacyPresenceShareOneTemporaryDecision() {
        add(STAMINA, 10, true, Reading.number(20));
        layout.hunger(ORIGINAL);
        assertEquals(ORIGINAL, frame(null, 49, 300).foodOwner);
        assertEquals(39, height(frame("1.2.0", 49, 300), STAMINA));
        FoodClaim claim = registry.acquireFood("jafs");
        FoodClaim rejected = registry.acquireFood("other");
        assertFalse(rejected.active());
        rejected.close();
        assertTrue(claim.active());
        assertEquals(HIDDEN, frame(null, 39, 300).foodOwner);
        layout.hunger(BARS);
        assertEquals(HIDDEN, frame(null, 39, 300).foodOwner);
        layout.hunger(ORIGINAL);
        assertEquals(39, height(frame("1.2.0", 49, 300), STAMINA));
        assertEquals(39, height(frame(null, 39, 300), STAMINA));
        assertEquals(39, height(frame("newer", 49, 300), STAMINA));
        assertEquals(59, height(frame("1.2.0", 59, 300), STAMINA));
        claim.close();
        FoodClaim replacement = registry.acquireFood("jafs");
        claim.close();
        assertTrue(replacement.active());
        replacement.close();
        assertEquals(ORIGINAL, frame(null, 49, 300).foodOwner);
        layout.hunger(HIDDEN);
        assertEquals(-1, height(frame(null, 39, 300), SurvivalLayout.HUNGER));
        layout.hunger(BARS);
        assertEquals(39, height(frame(null, 39, 300), SurvivalLayout.HUNGER));
    }

    @Test void jafsReusesTheMeasuredRowAcrossVersions() {
        add(STAMINA, 10, true, Reading.number(20));
        for (String version : new String[]{"1.0.0", "1.1.0", "1.2.0", "1.2.1", "future"}) {
            Stack land = frame(version, 49, 300);
            assertEquals(39, height(land, STAMINA), version);
            assertEquals(-1, height(land, SurvivalLayout.HUNGER), version);
            Stack water = frame(version, 49, 180);
            assertEquals(39, height(water, STAMINA), version);
            assertEquals(52, height(water, SurvivalLayout.AIR), version);
        }
    }

    @Test void otherReservationsSurviveMissingOrChangedFoodPass() {
        assertEquals(69, rightHeight("1.2.1", null, 39, 69)); // mounted
        assertEquals(49, rightHeight("1.2.1", null, 39, 49));
        assertEquals(49, rightHeight(null, true, 49, 49));
        assertEquals(49, rightHeight("1.2.1", false, 49, 49));
        assertEquals(59, rightHeight("1.2.1", true, 49, 59));
        assertEquals(49, rightHeight("1.2.1", true, 39, 49));
        assertEquals(39, rightHeight("1.2.1", true, 39, 39));
        assertEquals(39, rightHeight("1.2.1", true, 49, 49));
    }

    private int rightHeight(String jafs, Boolean canceled, int foodHeight, int atLayout) {
        Stack stack = layout.begin(39, jafs, false, 15, 300);
        if (canceled != null) stack.foodPass(canceled, foodHeight);
        stack.start(52, atLayout, () -> 91);
        stack.finish(427, 240);
        return stack.frame.rightHeight();
    }

    @Test void fullManaUnderFoodHandoffMovesAirOnlyInCompact() {
        add(STAMINA, 10, true, Reading.resource(60, 100));
        add(MANA, 20, true, Reading.resource(100, 100));
        Stack automatic = frame("1.2.0", 49, 240);
        layout.spacing(COMPACT);
        Stack compact = frame("1.2.0", 49, 240);
        assertEquals(39, height(automatic, STAMINA));
        assertEquals(39, height(compact, STAMINA));
        assertEquals(65, height(automatic, SurvivalLayout.AIR));
        assertEquals(52, height(compact, SurvivalLayout.AIR));
    }

    @Test void failedReadsAndDrawsLeaveOtherRowsAndClaimsIntact() {
        java.util.List<RuntimeException> faults = new java.util.ArrayList<>();
        SurvivalMeter food = new SurvivalMeter(faults::add);
        SurvivalMeter air = new SurvivalMeter(faults::add);
        Registration provider = add(MANA, 20, true, Reading.number(40));
        registry.capture();
        Integer broken = food.read(() -> { throw new IllegalStateException(); });
        Stack first = layout.begin(39, null, false, broken, air.read(() -> 120));
        assertEquals(ORIGINAL, first.foodOwner);
        assertEquals(BARS, first.airOwner);
        assertNull(food.read(() -> fail("should not retry")));
        FoodClaim claim = registry.acquireFood("jafs");
        air.draw(() -> { throw new IllegalArgumentException(); });
        Stack next = layout.begin(39, null, registry.foodClaimed(), broken, air.read(() -> 150));
        assertEquals(2, faults.size());
        assertTrue(claim.active());
        assertEquals(HIDDEN, next.foodOwner);
        assertEquals(ORIGINAL, next.airOwner);
        next.start(52, 39, () -> 91);
        registry.place(next, row -> PlanFixture.measure(row).outerWidth);
        next.finish(427, 240);
        assertEquals(BARS, provider.display());
        assertEquals(39, height(next, MANA));
    }

    @Test void hiddenStillSuppressesVanillaBubblesAfterADrawFailure() {
        SurvivalMeter air = new SurvivalMeter(failure -> {});
        assertTrue(layout.begin(39, null, false, 20, air.read(() -> 120)).suppressAir(false));
        air.draw(() -> { throw new IllegalStateException(); });
        Integer missing = air.read(() -> 120);
        assertNull(missing);
        assertFalse(layout.begin(39, null, false, 20, missing).suppressAir(true));
        layout.air(ORIGINAL);
        assertFalse(layout.begin(39, null, false, 20, missing).suppressAir(true));
        layout.air(HIDDEN);
        Stack hidden = layout.begin(39, null, false, 20, missing);
        assertTrue(hidden.suppressAir(false));
        assertTrue(hidden.suppressAir(true));
        hidden.start(52, 39, () -> 91);
        hidden.airPass(() -> 91);
        hidden.finish(427, 240);
        assertEquals(-1, height(hidden, SurvivalLayout.AIR));
        assertEquals(39, hidden.frame.rightHeight());
    }

    @Test void rightAnchorUsesMeasuredOutsideLabelsForFoodAndAir() {
        layout.groups.group("corner", HudGroups.Anchor.TOP_RIGHT, HudGroups.Growth.DOWN, -4, 5);
        layout.groups.assign(SurvivalLayout.HUNGER, "corner", 0);
        layout.groups.assign(SurvivalLayout.AIR, "corner", 1);
        Stack stack = layout.begin(39, null, false, 18, 290);
        stack.foodPass(false, 39);
        stack.start(39, 39, () -> 105);
        stack.airPass(() -> 112);
        stack.finish(320, 240);
        assertEquals(211, stack.frame.box(SurvivalLayout.HUNGER).left);
        assertEquals(204, stack.frame.box(SurvivalLayout.AIR).left);
        assertEquals(39, stack.frame.rightHeight());
    }

    @Test void measuredToughnessGapKeepsShieldIconStationary() {
        RatingSlot slot = new RatingSlot();
        int armorEnd = 26;
        MeterPlan measured = PlanFixture.measure(Reading.number(0.004));
        Presentation.Spec spec = layout.presentation.get("justsomebars:toughness");
        slot.measure(true, measured, spec, 12, 1, 9);
        int shieldX = armorEnd + slot.width();
        assertEquals(armorEnd + 14 + measured.labelWidth, shieldX);
        slot.measure(true, null, spec, 12, 1, 9);
        assertEquals(shieldX, armorEnd + slot.width());
        slot.measure(false, null, spec, 12, 1, 9);
        assertEquals(0, slot.width());
        slot.measure(true, null, spec, 12, 1, 9);
        assertEquals(26, slot.width());
    }

    @Test void fixedRatingSlotsRequireAnAvailableOwnedValue() {
        DefenseFrame raw = new DefenseFrame(30D, 0D, 6D);
        DefenseOwnership own = DefenseOwnership.resolve(true, true, DefenseOwnership.Shield.BARS, true, true);
        assertFalse(own.project(raw, layout).fixedToughness);
        layout.spacing(FIXED);
        DefenseFrame ratings = own.project(raw, layout);
        assertTrue(ratings.fixedToughness);
        assertNull(ratings.toughness);
        assertEquals(6, ratings.shielding);
        assertFalse(own.project(new DefenseFrame(null, 0D), layout).isEmpty());
        assertTrue(own.project(DefenseFrame.EMPTY, layout).isEmpty());
        layout.spacing("justsomebars:toughness", COMPACT);
        assertTrue(own.project(new DefenseFrame(null, 0D), layout).isEmpty());
    }
}

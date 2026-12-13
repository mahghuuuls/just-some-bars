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

    private Stack frame(String jafs, int height, int air) {
        registry.capture();
        Stack stack = layout.begin(39, jafs, registry.foodClaimed(), 15, air);
        stack.foodPass(jafs != null, height);
        assertTrue(stack.start(52, height));
        registry.place(stack);
        stack.airPass();
        assertFalse(stack.start(52, 99));
        registry.draw(row -> {});
        return stack;
    }

    @Test void collisionOrderSurvivesReversedRegistrationAndAirRecovery() {
        Registration b = add(MANA, 10, true, Reading.resource(30, 100));
        Registration a = add(STAMINA, 10, true, Reading.resource(40, 100));
        Stack initial = frame(null, 39, 120);
        assertEquals(39, initial.foodHeight());
        assertEquals(52, initial.height(STAMINA));
        assertEquals(65, initial.height(MANA));
        assertEquals(78, initial.airHeight());
        assertEquals(91, initial.rightHeight());
        a.release();
        b.release();
        add(STAMINA, 10, true, Reading.resource(40, 100));
        add(MANA, 10, true, Reading.resource(30, 100));
        Stack next = frame(null, 39, 300);
        assertEquals(-1, next.airHeight());
        assertEquals(78, next.rightHeight());
        assertEquals(initial.height(STAMINA), next.height(STAMINA));
        assertEquals(initial.height(MANA), next.height(MANA));
    }

    @Test void overridesAndTemporaryRevealsNeverRewriteTheOrder() {
        Registration a = add(STAMINA, 10, true, Reading.resource(100, 100));
        add(MANA, 20, true, Reading.resource(30, 100));
        assertEquals(65, frame(null, 39, 80).height(MANA));
        layout.spacing(COMPACT);
        assertEquals(52, frame(null, 39, 80).height(MANA));
        layout.spacing(MANA, FIXED);
        assertEquals(65, frame(null, 39, 80).airHeight());
        layout.spacing(STAMINA, FIXED);
        assertEquals(78, frame(null, 39, 80).airHeight());
        layout.spacing(STAMINA, null);
        assertTrue(a.feedback().confirmedShortage(1));
        assertEquals(78, frame(null, 39, 80).airHeight());
        time = 300;
        assertEquals(65, frame(null, 39, 80).airHeight());
        layout.spacing(FIXED);
        assertEquals(65, frame(null, 39, 80).height(MANA));
        a.release();
        assertEquals(52, frame(null, 39, 80).height(MANA));
    }

    @Test void absenceAndExplicitHidingAlwaysReleaseSpace() {
        add("test:empty", 0, true, Reading.ABSENT);
        add("test:pending", 1, true, Reading.PENDING);
        add(STAMINA, 10, false, Reading.resource(100, 100));
        add(MANA, 20, true, Reading.resource(40, 100));
        assertEquals(52, frame(null, 39, 1).height(MANA));
        layout.spacing(FIXED);
        assertEquals(65, frame(null, 39, 1).height(MANA));
        registry.configure(STAMINA, new FeedbackPolicy(HIDDEN, true, true, true, true, 1));
        assertEquals(52, frame(null, 39, 1).height(MANA));
        layout.air(ORIGINAL);
        assertEquals(-1, frame(null, 39, 1).airHeight());
    }

    @Test void signalAndLegacyPresenceShareOneTemporaryDecision() {
        add(STAMINA, 10, true, Reading.number(20));
        layout.hunger(ORIGINAL);
        assertEquals(ORIGINAL, frame(null, 49, 300).foodOwner);
        assertEquals(39, frame("1.2.0", 49, 300).height(STAMINA));
        FoodClaim claim = registry.acquireFood("jafs");
        FoodClaim rejected = registry.acquireFood("other");
        assertFalse(rejected.active());
        rejected.close();
        assertTrue(claim.active());
        assertEquals(HIDDEN, frame(null, 39, 300).foodOwner);
        layout.hunger(BARS);
        assertEquals(HIDDEN, frame(null, 39, 300).foodOwner);
        layout.hunger(ORIGINAL);
        assertEquals(39, frame("1.2.0", 49, 300).height(STAMINA));
        assertEquals(39, frame(null, 39, 300).height(STAMINA));
        assertEquals(49, frame("newer", 49, 300).height(STAMINA));
        assertEquals(59, frame("1.2.0", 59, 300).height(STAMINA));
        claim.close();
        FoodClaim replacement = registry.acquireFood("jafs");
        claim.close();
        assertTrue(replacement.active());
        replacement.close();
        assertEquals(ORIGINAL, frame(null, 49, 300).foodOwner);
        layout.hunger(HIDDEN);
        assertEquals(-1, frame(null, 39, 300).foodHeight());
        layout.hunger(BARS);
        assertEquals(39, frame(null, 39, 300).foodHeight());
    }

    @Test void fullManaUnderFoodHandoffMovesAirOnlyInCompact() {
        add(STAMINA, 10, true, Reading.resource(60, 100));
        add(MANA, 20, true, Reading.resource(100, 100));
        Stack automatic = frame("1.2.0", 49, 240);
        layout.spacing(COMPACT);
        Stack compact = frame("1.2.0", 49, 240);
        assertEquals(39, automatic.height(STAMINA));
        assertEquals(39, compact.height(STAMINA));
        assertEquals(65, automatic.airHeight());
        assertEquals(52, compact.airHeight());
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
        next.start(52, 39);
        registry.place(next);
        assertEquals(BARS, provider.display());
        assertEquals(39, next.height(MANA));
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
        hidden.start(52, 39);
        hidden.airPass();
        assertEquals(-1, hidden.airHeight());
        assertEquals(39, hidden.rightHeight());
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

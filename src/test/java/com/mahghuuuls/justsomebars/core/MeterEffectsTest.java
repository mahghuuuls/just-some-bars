package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;
import com.mahghuuuls.justsomebars.core.MeterEffects.Frame;
import com.mahghuuuls.justsomebars.core.MeterEffects.Style;
import com.mahghuuuls.justsomebars.core.MeterEffects.Trail;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicReference;

import static com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset.*;
import static com.mahghuuuls.justsomebars.core.HealthFrame.Bonus.*;
import static com.mahghuuuls.justsomebars.core.HealthFrame.Owner.*;
import static org.junit.jupiter.api.Assertions.*;

class MeterEffectsTest {
    private final MeterEffects effects = new MeterEffects();
    private final MeterEffects.Clock clock = effects.new Clock("hp");

    private Frame read(int hp, long now) {
        return clock.sample(this, Reading.resource(hp, 20), true, true, now);
    }

    @Test void defaultLossAndContractionDoNotFollowFrameRate() {
        read(20, 0);
        assertEquals(1, read(12, 20).edge);
        assertEquals(1, read(12, 270).edge);
        assertEquals(.8, read(12, 520).edge, .0001);
        assertEquals(0, read(12, 770).opacity);
        assertEquals(.6, read(0, 771).edge);
        assertEquals(0, read(20, 772).opacity);
    }

    @Test void multipleHitsRetainOnlyTheVisiblePartAndHealingDoesNotRestart() {
        read(20, 0);
        read(16, 10);
        read(13, 210);
        assertEquals(1, read(13, 460).edge);
        assertEquals(.825, read(10, 710).edge, .0001);
        assertEquals(.825, read(12, 960).edge, .0001);
        assertEquals(.6625, read(12, 1210).edge, .0001);
        assertEquals(0, read(14, 1211).opacity);
        assertEquals(0, read(14, 1212).opacity);
    }

    @Test void styleTimingAndAccessibility() {
        for (Style style : Style.values()) {
            clock.clear();
            effects.preset(NORMAL);
            effects.trail("hp", new Trail(style, 0, 200, 0x112233, .6F));
            read(20, 0);
            read(0, 10);
            Frame half = read(0, 110);
            assertEquals(style == Style.FADE ? 1 : .5, half.edge);
            assertEquals(style == Style.SHRINK ? .6 : .3, half.opacity, .0001);
            assertEquals(0x112233, half.color);
            effects.preset(REDUCED);
            assertTrue(read(0, 110).opacity < half.opacity);
            effects.preset(OFF);
            assertEquals(0, read(0, 110).opacity);
            effects.preset(NORMAL);
            assertEquals(0, read(0, 111).opacity);
        }
    }

    @Test void independentPoolsAndDiscontinuities() {
        MeterEffects.Clock gold = effects.new Clock("bonus");
        read(20, 0);
        gold.sample(this, Reading.scaled(10, 0, 20), true, true, 0);
        read(12, 10);
        assertEquals(.5, gold.sample(this, Reading.scaled(4, 0, 20), true, true, 500).edge);
        assertEquals(.8, read(12, 510).edge, .0001);
        assertEquals(0, clock.sample(this, Reading.resource(10, 40), true, true, 520).opacity);
        assertEquals(0, clock.sample(new Object(), Reading.resource(5, 40), true, true, 530).opacity);
        read(20, 540);
        assertEquals(0, clock.sample(this, Reading.resource(2, 20), false, true, 550).opacity);
        assertEquals(0, read(1, 560).opacity);
    }

    @Test void bonusUsesCurrentHealthLimitOnlyForGeometry() {
        for (int hp : new int[]{5, 20}) {
            HealthFrame frame = HealthFrame.capture(BARS, hp, 20, 10);
            assertEquals(.5, LabelFormat.fraction(frame.bonus()));
            assertEquals(.25, LabelFormat.fraction(HealthFrame.capture(BARS, hp, 40, 10).bonus()));
            assertEquals(hp / 20D, LabelFormat.fraction(frame.reading()));
            assertEquals(Reading.Range.DISPLAY, frame.bonus().range);
            assertEquals(BESIDE, frame.effective(OVERLAY, true));
            for (HealthFrame.Bonus option : HealthFrame.Bonus.values()) assertEquals(option, frame.effective(option, false));
        }
        assertEquals(HealthFrame.Bonus.HIDDEN, HealthFrame.capture(BARS, 18, 20, 0).effective(SEPARATE, false));
        for (HealthFrame.Owner owner : HealthFrame.Owner.values()) {
            HealthFrame frame = HealthFrame.capture(owner, 18, 20, 4);
            assertEquals(owner == BARS ? SEPARATE : HealthFrame.Bonus.HIDDEN, frame.effective(SEPARATE, false));
        }
        Entry entry = new Entry("test:bonus", "Gold", null, EnumSet.of(Entry.Mode.INSIDE), Entry.Mode.INSIDE,
                Entry.Side.LEFT, 0, 0, 0);
        Presentation settings = new Presentation();
        settings.select(entry.id, null, Presentation.Content.CURRENT_MAX, Presentation.Format.AUTOMATIC, true);
        for (int points : new int[]{4, 20, 30, 20}) {
            Reading r = HealthFrame.capture(BARS, 18, 20, points).bonus();
            MeterPlan plan = new MeterPlan(entry, r, settings.get(entry.id), 1, 200, 9, s -> s.length() * 6, true);
            assertEquals((points > 20 ? "!+" : "+") + points, plan.text);
            assertEquals(points < 20 ? 15 : 76, plan.fill);
        }
    }

    @Test void automaticBadgeReservesIconSpaceAndUsesActualRemainingWidth() {
        Entry badge = new Entry("test:badge", "Bonus", "test:icon", EnumSet.of(Entry.Mode.VALUE),
                Entry.Mode.VALUE, Entry.Side.LEFT, 0, 0, 0);
        Reading bonus = HealthFrame.capture(BARS, 18, 20, 1000000).bonus();
        Presentation.Spec spec = new Presentation().get(badge.id);
        MeterPlan narrow = new MeterPlan(badge, bonus, spec, 1, 37, 9, s -> s.length() * 6, true);
        assertEquals("!+1M", narrow.text);
        assertEquals(36, narrow.outerWidth);
        assertFalse(narrow.warning());
        Presentation exact = new Presentation();
        exact.select(badge.id, null, Presentation.Content.CURRENT, Presentation.Format.EXACT, true);
        MeterPlan uncut = new MeterPlan(badge, bonus, exact.get(badge.id), 1, 37, 9, s -> s.length() * 6, true);
        assertEquals("!+1000000", uncut.text);
        assertTrue(uncut.textOverflow);
        assertTrue(uncut.outside);
        assertEquals("!+1000000", new MeterPlan(badge, bonus, spec, 1, 80, 9,
                s -> s.length() * 6, true).text);
    }

    @Test void nativeFallbackBreaksLossHistory() {
        ProviderRegistry registry = new ProviderRegistry(() -> true, x -> null, (message, cause) -> {});
        Entry e = new Entry("test:shield", "Pool", null, EnumSet.allOf(Entry.Mode.class),
                Entry.Mode.BAR, Entry.Side.LEFT, 0, 0, 5);
        AtomicReference<Reading> source = new AtomicReference<>(Reading.resource(80, 100).withDamageTrail());
        Registration handle = registry.accept("test", e, () -> {
            if (source.get() == null) throw new IllegalStateException("reader offline");
            return source.get();
        });
        AtomicReference<ProviderRow> row = new AtomicReference<>();
        registry.capture();
        registry.draw(row::set);
        assertEquals(80, row.get().reading.value);
        source.set(null);
        registry.capture();
        assertEquals(Registration.Display.ORIGINAL, handle.display());
        registry.draw(unexpected -> fail("fallback drew custom row"));
        source.set(Reading.resource(30, 100).withDamageTrail());
        registry.capture();
        registry.draw(row::set);
        assertEquals(30, row.get().reading.value);
        assertEquals(0, row.get().effects.opacity);
    }

    @Test void markerIsIndependentOfAnimationAndDoesNotChangeGeometry() {
        Reading base = Reading.scaled(5, -20, 80);
        effects.preset(OFF);
        for (double threshold : new double[]{-20, 50, 80, 81, -21, Double.NaN, Double.POSITIVE_INFINITY}) {
            Reading r = base.withThreshold(threshold, 0x778899);
            Frame f = clock.sample(this, r, true, true, 1);
            int expected = threshold == -20 ? 0 : threshold == 50 ? 70 : threshold == 80 ? 99 : -1;
            assertEquals(expected, f.markerPixel(100));
            assertEquals(25, PlanFixture.measure(r).fill);
        }
        assertEquals(-1, clock.sample(this, base, true, true, 2).markerPixel(100));
    }

    @Test void registeredProviderControlsOneMarkerAndMayRecommendTrails() {
        SurvivalLayout layout = new SurvivalLayout();
        ProviderRegistry registry = new ProviderRegistry(() -> true, x -> null,
                (message, cause) -> fail(message), () -> this, () -> 10, layout);
        Entry e = new Entry("test:shield", "Pool", null, EnumSet.allOf(Entry.Mode.class),
                Entry.Mode.INSIDE, Entry.Side.LEFT, 0, 0, 5);
        AtomicReference<Reading> source = new AtomicReference<>();
        registry.accept("test", e, source::get);
        AtomicReference<ProviderRow> row = new AtomicReference<>();
        Runnable frame = () -> {
            row.set(null);
            registry.capture();
            registry.draw(row::set);
            assertEquals(0, row.get().highlight);
        };
        for (Entry.Mode mode : Entry.Mode.values()) {
            layout.presentation.select(e.id, mode, Presentation.Content.CURRENT, Presentation.Format.EXACT, false);
            source.set(Reading.resource(80, 100).withThreshold(40, 123).withDamageTrail());
            frame.run();
            boolean numeric = mode == Entry.Mode.VALUE;
            assertEquals(numeric ? -1 : 40, row.get().effects.markerPixel(100));
            source.set(Reading.resource(30, 100).withDamageTrail().withThreshold(60, 456));
            frame.run();
            Frame moved = row.get().effects;
            assertEquals(numeric ? -1 : 60, moved.markerPixel(100));
            if (!numeric) assertEquals(456, moved.markerRgb);
            assertEquals(!numeric, moved.opacity > 0);
            layout.effects.marker(e.id, false);
            frame.run();
            assertEquals(-1, row.get().effects.markerPixel(100));
            assertEquals(moved.opacity, row.get().effects.opacity);
            layout.effects.marker(e.id, true);
            source.set(Reading.resource(10, 100));
            frame.run();
            assertEquals(-1, row.get().effects.markerPixel(100));
            assertEquals(0, row.get().effects.opacity);
        }
        layout.presentation.select(e.id, Entry.Mode.INSIDE, Presentation.Content.CURRENT,
                Presentation.Format.EXACT, false);
        for (boolean disabled : new boolean[]{false, true, false}) {
            layout.effects.trail(e.id, disabled ? Trail.OFF : null);
            source.set(Reading.resource(100, 100).withDamageTrail().withThreshold(40, 1));
            frame.run();
            source.set(Reading.resource(20, 100).withDamageTrail().withThreshold(40, 1));
            frame.run();
            assertEquals(!disabled, row.get().effects.opacity > 0);
            assertEquals(40, row.get().effects.markerPixel(100));
            assertEquals(20, row.get().reading.value);
            assertEquals(20, PlanFixture.measure(row.get()).fill);
        }
    }
}

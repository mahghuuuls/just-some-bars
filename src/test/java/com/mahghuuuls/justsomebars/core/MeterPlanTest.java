package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static com.mahghuuuls.justsomebars.core.Presentation.Content.*;
import static com.mahghuuuls.justsomebars.core.Presentation.Dimension.*;
import static com.mahghuuuls.justsomebars.core.Presentation.Format.*;
import static org.junit.jupiter.api.Assertions.*;

class MeterPlanTest {
    private final Entry mana = new Entry("sample:mana", "Mana", "sample:mana.png",
            EnumSet.allOf(Mode.class), Mode.INSIDE, Entry.Side.RIGHT, 20, 0, 5);
    private final Presentation settings = new Presentation();

    private MeterPlan plan(Reading r, int scale) {
        return new MeterPlan(mana, r, settings.get(mana.id), scale, 213, 9, text -> text.length() * 6);
    }

    @Test void levelClearanceUsesActualIconInsetAndLabelHeight() {
        settings.global(HEIGHT, 9);
        settings.global(ICON, 10);
        HudGroups groups = new HudGroups();
        groups.group("slot", HudGroups.Anchor.BOTTOM_LEFT, HudGroups.Growth.UP, 200, -36);
        groups.assign(mana.id, "slot", null);
        for (int percent : new int[]{50, 250, 50}) {
            settings.global(TEXT_PERCENT, percent);
            MeterPlan meter = plan(Reading.resource(50, 100), 2);
            HudGroups.Frame frame = groups.new Frame();
            frame.add(mana.id, mana.side, 0, meter.outerWidth, meter.height, 1);
            frame.overflow(mana.id, meter.above(), meter.below(), 0);
            frame.place(480, 270, 39, 39);
            if (percent == 50) {
                assertEquals(1, meter.above());
                assertEquals(0, meter.below());
                assertEquals(234, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
            } else {
                assertTrue(meter.below() > 0);
                assertEquals(335, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
            }
        }
    }

    @Test void contentNeverResizesOrRecomputesTheResource() {
        Reading r = Reading.resource(18, 20);
        assertEquals("18", plan(r, 2).text);
        String[] expected = {"18", "18/20", "-2", "90%"};
        for (Mode mode : new Mode[]{Mode.INSIDE, Mode.BESIDE}) {
            int index = 0;
            for (Presentation.Content content : Presentation.Content.values()) {
                settings.select(mana.id, mode, content, AUTOMATIC, true);
                MeterPlan p = plan(r, 2);
                assertEquals(expected[index++], p.text);
                assertEquals(80, p.width);
                assertEquals(68, p.fill);
                assertFalse(p.warning());
            }
        }
        assertEquals(38, plan(Reading.resource(10, 20), 2).fill);
        assertEquals(19, plan(Reading.resource(10, 40), 2).fill);
    }

    @Test void modesAndIconsAreIndependentAndSegmentsHaveRealWidths() {
        for (Mode mode : Mode.values()) {
            settings.select(mana.id, mode, CURRENT, AUTOMATIC, true);
            MeterPlan on = plan(Reading.resource(3, 5), 1);
            settings.select(mana.id, mode, CURRENT, AUTOMATIC, false);
            MeterPlan off = plan(Reading.resource(3, 5), 1);
            assertEquals(mode, off.mode);
            assertEquals(mode, on.mode);
            assertEquals(11, on.outerWidth - off.outerWidth);
            assertEquals(on.fill, off.fill);
            assertEquals(mode == Mode.VALUE ? 0 : 46, on.fill);
            assertEquals(mode == Mode.SEGMENTED ? 5 : 0, on.segments);
            assertEquals(mode == Mode.SEGMENTED || mode == Mode.BAR ? "" : "3", on.text);
        }
        settings.select(mana.id, Mode.SEGMENTED, CURRENT, EXACT, true);
        settings.override(mana.id, WIDTH, 10);
        assertTrue(plan(Reading.resource(3, 5), 2).segmentOverflow);
    }

    @Test void distinguishesSignedScaleFromTrueMaximum() {
        Reading signed = Reading.scaled(0, -100, 100);
        settings.select(mana.id, Mode.INSIDE, PERCENT, EXACT, true);
        assertEquals("50%", plan(signed, 1).text);
        assertEquals(38, plan(signed, 1).fill);
        assertEquals("100%", plan(Reading.scaled(200, -100, 100), 1).text);
        assertEquals("0%", plan(Reading.scaled(-200, -100, 100), 1).text);
        for (Presentation.Content content : new Presentation.Content[]{CURRENT_MAX, MISSING}) {
            settings.select(mana.id, Mode.INSIDE, content, EXACT, true);
            assertEquals("0", plan(signed, 2).text);
            assertEquals("-42", plan(Reading.number(-42), 2).text);
            assertEquals(Mode.VALUE, plan(Reading.number(-42), 2).mode);
        }
        assertEquals("-0.1", plan(Reading.resource(0.2, 0.3), 2).text);
        assertThrows(IllegalArgumentException.class, () -> Reading.scaled(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> Reading.resource(10, 0));
        assertThrows(IllegalArgumentException.class, () -> plan(Reading.ABSENT, 1));
    }

    @Test void automaticUsesOutlinedFontBoundsAndExactPreservesOverflow() {
        Reading large = Reading.resource(12500, 25000);
        settings.select(mana.id, Mode.INSIDE, CURRENT_MAX, AUTOMATIC, true);
        assertEquals("12500/25000", plan(large, 1).text);
        settings.override(mana.id, WIDTH, 71);
        assertEquals("12500/25000", plan(large, 1).text);
        settings.override(mana.id, WIDTH, 70);
        assertEquals("12.5K/25K", plan(large, 1).text);
        settings.override(mana.id, WIDTH, 62);
        assertEquals("12.5K/25K", plan(large, 1).text);
        assertFalse(plan(large, 1).warning());
        assertEquals("12500/25000", plan(large, 2).text);
        assertEquals("850/1000", plan(Reading.resource(850, 1000), 1).text);
        settings.select(mana.id, Mode.INSIDE, CURRENT_MAX, EXACT, true);
        assertEquals("12500/25000", plan(large, 1).text);
        assertTrue(plan(large, 1).textOverflow);
        settings.select(mana.id, Mode.INSIDE, CURRENT, AUTOMATIC, true);
        settings.override(mana.id, WIDTH, 36);
        assertEquals("1.25M", plan(Reading.resource(1250000, 3000000), 1).text);
    }

    @Test void outsideTextAndIconNeverCrossTheInnerEdge() {
        settings.override(mana.id, WIDTH, 38);
        settings.select(mana.id, Mode.INSIDE, CURRENT_MAX, EXACT, true);
        MeterPlan wide = plan(Reading.resource(12500, 25000), 1);
        assertTrue(wide.warning());
        assertEquals(200, wide.labelX(200, true) + wide.labelWidth);
        assertEquals(200, wide.labelX(200, false));
        assertEquals(wide.labelWidth + 11, wide.outerWidth);
        MeterPlan number = plan(Reading.number(-42), 2);
        assertEquals(11, number.outerWidth - number.labelOffset - number.labelWidth);
        assertEquals("18.2", plan(HealthFrame.capture(HealthFrame.Owner.BARS, 18.2F, 20, 0).reading(), 2)
                .text.split("/")[0]);
    }

    @Test void compactRatingsKeepBothStacksAlignedWithoutEnlargingIcons() {
        for (int height : new int[]{12, 16}) {
            settings.global(HEIGHT, height);
            Presentation.Spec spec = settings.get(mana.id);
            RatingSlot slot = new RatingSlot();
            MeterPlan visible = plan(Reading.number(8), 2);
            assertEquals(9, visible.iconSize);
            for (boolean fixed : new boolean[]{false, true}) {
                slot.measure(fixed, fixed ? null : visible, spec, 12, 2, 9);
                HudGroups.Frame frame = new HudGroups().new Frame();
                frame.rating("armor", 0, slot.width(), slot.step() - spec.gap, spec.gap);
                frame.add("mana", Entry.Side.RIGHT, 0, 91, height, spec.gap);
                frame.add("left", Entry.Side.LEFT, 1, 91, height, spec.gap);
                frame.add("right", Entry.Side.RIGHT, 1, 91, height, spec.gap);
                frame.place(480, 270, 52, 52);
                assertEquals(height, frame.box("armor").height);
                assertEquals(frame.box("right").bottom, frame.box("left").bottom);
                assertEquals(frame.rightHeight(), frame.leftHeight());
            }
            slot.measure(false, null, spec, 12, 2, 9);
            assertEquals(0, slot.step());
        }
        settings.override(mana.id, ICON, 20);
        RatingSlot large = new RatingSlot();
        large.measure(false, plan(Reading.number(8), 2), settings.get(mana.id), 12, 2, 9);
        assertEquals(21, large.step());
    }

    @Test void enlargedRatingRetainsRowAboveWhenTemporarilyHidden() {
        settings.override(mana.id, TEXT_PERCENT, 200);
        Presentation.Spec spec = settings.get(mana.id);
        RatingSlot slot = new RatingSlot();
        MeterPlan visible = plan(Reading.number(8), 1);
        assertEquals(18, visible.labelHeight);
        for (MeterPlan cell : new MeterPlan[]{visible, null, visible}) {
            slot.measure(true, cell, spec, 24, 1, 9);
            assertEquals(71, 52 + slot.step());
        }
        slot.measure(false, null, spec, 24, 1, 9);
        assertEquals(0, slot.step());
    }

    @Test void compactScalesEachNumberAndHandlesExtremeValues() {
        settings.select(mana.id, Mode.INSIDE, CURRENT_MAX, COMPACT, false);
        assertEquals("1.25M/3M", plan(Reading.resource(1250000, 3000000), 2).text);
        assertEquals("2.5B/5B", plan(Reading.resource(2.5e9, 5e9), 1).text);
        assertEquals("-1.25M", plan(Reading.number(-1250000), 2).text);
        assertEquals("1M", plan(Reading.number(999999), 2).text);
        assertEquals("1.8E308", plan(Reading.number(Double.MAX_VALUE), 1).text);
        assertEquals("0.004", plan(Reading.number(0.004), 1).text);
        settings.override(mana.id, WIDTH, 12);
        assertTrue(plan(Reading.number(Double.MAX_VALUE), 1).warning());
    }

    @Test void individualDimensionsInheritIndependentlyAndReportBadFits() {
        for (Presentation.Dimension d : Presentation.Dimension.values()) {
            settings.override(mana.id, d, 18);
            settings.global(d, 24);
            assertEquals(18, field(settings.get(mana.id), d));
            assertEquals(24, field(settings.get("other"), d));
            settings.override(mana.id, d, null);
            assertEquals(24, field(settings.get(mana.id), d));
        }
        settings.override(mana.id, ICON, 26);
        assertTrue(plan(Reading.resource(4, 10), 1).iconOverlap);
        settings.override(mana.id, ICON, 9);
        settings.override(mana.id, TEXT_PERCENT, 400);
        assertTrue(plan(Reading.resource(4, 10), 1).textOverflow);
        settings.override(mana.id, TEXT_PERCENT, 100);
        assertFalse(plan(Reading.resource(4, 10), 1).warning());
    }

    private int field(Presentation.Spec s, Presentation.Dimension d) {
        switch (d) {
            case WIDTH: return s.width;
            case HEIGHT: return s.height;
            case ICON: return s.iconSize;
            case GAP: return s.gap;
            default: return s.textPercent;
        }
    }
}

package com.mahghuuuls.justsomebars.core;

import org.junit.jupiter.api.Test;

import static com.mahghuuuls.justsomebars.core.HudGroups.Anchor.*;
import static com.mahghuuuls.justsomebars.core.HudGroups.Growth.*;
import static com.mahghuuuls.justsomebars.api.v1.Entry.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class HudGroupsTest {
    private final HudGroups layout = new HudGroups();

    @Test void defaultStacksHaveSymmetricClearanceAtEvenAndOddWidths() {
        for (int w : new int[]{320, 481, 960}) {
            HudGroups.Frame frame = layout.new Frame();
            for (int i = 0; i < 7; i++) {
                frame.add("l" + i, LEFT, i, 91, 12, 1);
                frame.add("r" + i, RIGHT, i, 91, 12, 1);
            }
            frame.place(w, 240, 39, 39);
            for (int i = 0; i < 7; i++) {
                HudGroups.Box l = frame.box("l" + i), r = frame.box("r" + i);
                assertEquals(w / 2 - 1, l.edge(LEFT));
                assertEquals(w / 2 + 1, r.edge(RIGHT));
                assertEquals(210 - 13 * i, l.bottom);
                assertEquals(l.bottom, r.bottom);
                assertFalse(l.clipped(w, 240) || r.clipped(w, 240));
            }
        }
    }

    @Test void textClearsOnlyHotbarRowsAndReleasesSpaceWhenTheyDisappear() {
        layout.group("corner", TOP_RIGHT, DOWN, 0, 5);
        layout.assign("other", "corner", null);
        for (int count : new int[]{0, 1, 2, 7, 7, 0}) {
            HudGroups.Frame frame = layout.new Frame();
            frame.add("other", RIGHT, 0, 91, 12, 1);
            for (int i = 0; i < count; i++) frame.add("bar" + i, RIGHT, i, 91, 12, 1);
            frame.place(480, 270, 89, 39);
            assertEquals(0, frame.textClearance());
            int item = frame.textOffset(59, false, 270);
            assertEquals(count < 2 ? 0 : item + 11, frame.textClearance());
            int action = frame.textOffset(68, true, 270);
            assertEquals(count < 2 ? 0 : action + 15, frame.textClearance());
            assertEquals(count < 2 ? 59 : 30 + count * 13 - 1 + 11, item);
            assertEquals(item + 9, action);
            assertEquals(165, frame.textOffset(165, true, 270));
            assertTrue(frame.textOffset(68, true, 120) <= 115);
        }
    }

    @Test void everyAnchorRetainsOffsetsAcrossScaledSizes() {
        for (int scale : new int[]{1, 2, 3}) {
            int w = 960 / scale, h = 720 / scale;
            for (HudGroups.Anchor anchor : HudGroups.Anchor.values()) {
                boolean top = anchor.name().startsWith("TOP_");
                layout.group("main", anchor, top ? DOWN : UP, 5, -3);
                layout.assign("bar", "main", 0);
                HudGroups.Frame frame = layout.new Frame();
                frame.add("bar", RIGHT, 0, 80, 12, 1);
                frame.place(w, h, 39, 39);
                HudGroups.Box box = frame.box("bar");
                int x;
                switch (anchor) {
                    case TOP_RIGHT: case BOTTOM_RIGHT: x = w - 80; break;
                    case TOP_CENTER: x = (w - 80) / 2; break;
                    case HOTBAR_LEFT: x = w / 2 - 80; break;
                    case HOTBAR_RIGHT: x = w / 2; break;
                    default: x = 0;
                }
                assertEquals(x + 5, box.left);
                assertEquals((top ? 12 : anchor.name().startsWith("HOTBAR") ? h - 30 : h) - 3, box.bottom);
                assertEquals(top || anchor == BOTTOM_RIGHT, box.clipped(w, h));
            }
        }
    }

    @Test void savedOrderWinsTiesThenStableIdAndGrowth() {
        layout.group("pool", TOP_LEFT, DOWN, 7, 20);
        layout.assign("z", "pool", 2);
        layout.assign("a", "pool", null);
        HudGroups.Frame frame = layout.new Frame();
        frame.add("a", RIGHT, 2, 91, 12, 1);
        frame.add("z", RIGHT, 2, 80, 10, 3);
        frame.add("health", LEFT, 0, 91, 12, 1);
        frame.place(400, 240, 39, 39);
        assertEquals(30, frame.box("z").bottom);
        assertEquals(45, frame.box("a").bottom);
        assertEquals(210, frame.box("health").bottom);
        assertEquals(39, frame.rightHeight());
        assertFalse(frame.box("z").intersects(frame.box("a")));
        layout.group("pool", TOP_LEFT, UP, 7, 20);
        layout.assign("a", "pool", 2);
        frame = layout.new Frame();
        frame.add("z", RIGHT, 2, 80, 10, 3);
        frame.add("a", RIGHT, 2, 91, 12, 1);
        frame.place(400, 240, 39, 39);
        assertEquals(32, frame.box("a").bottom);
        assertEquals(19, frame.box("z").bottom);
    }

    @Test void onlyUnchangedMeasurementsCanReuseGeometry() {
        HudGroups.Frame first = layout.new Frame();
        first.add("a", RIGHT, 2, 80, 12, 1);
        first.place(320, 240, 39, 39);
        HudGroups.Frame same = layout.new Frame();
        same.add("a", RIGHT, 2, 80, 12, 1);
        same.place(320, 240, 39, 39);
        assertSame(first.box("a"), same.box("a"));
        HudGroups.Frame nativeOffset = layout.new Frame();
        nativeOffset.add("a", RIGHT, 2, 80, 12, 1);
        nativeOffset.place(320, 240, 39, 49);
        assertEquals(200, nativeOffset.box("a").bottom);
        assertEquals(210, first.box("a").bottom);
        HudGroups.Frame resized = layout.new Frame();
        resized.add("a", RIGHT, 2, 90, 12, 1);
        resized.place(320, 240, 39, 49);
        assertEquals(90, resized.box("a").width);
    }

    @Test void compactRatingsShareOneRowAndCanMoveSeparately() {
        layout.group("corner", TOP_RIGHT, DOWN, -5, 8);
        layout.assign("armor", "corner", 1);
        layout.assign("shield", "corner", 0);
        HudGroups.Frame frame = layout.new Frame();
        frame.rating("armor", 1, 20, 9, 1);
        frame.rating("shield", 2, 24, 12, 1);
        frame.rating("toughness", 3, 15, 9, 1);
        frame.place(400, 240, 39, 39);
        assertEquals(351, frame.box("shield").left);
        assertEquals(375, frame.box("armor").left);
        assertEquals(20, frame.box("armor").bottom);
        assertEquals(20, frame.box("shield").bottom);
        assertEquals(12, frame.box("armor").height);
        assertEquals(12, frame.box("shield").height);
        assertEquals(9, frame.box("toughness").height);
        assertEquals(108, frame.box("toughness").left);
        assertEquals(49, frame.leftHeight());
    }
}

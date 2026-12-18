package com.mahghuuuls.justsomebars.core;

import org.junit.jupiter.api.Test;

import static com.mahghuuuls.justsomebars.api.v1.Entry.Side.*;
import static com.mahghuuuls.justsomebars.core.HudGroups.Anchor.BOTTOM_LEFT;
import static com.mahghuuuls.justsomebars.core.HudGroups.Growth.UP;
import static org.junit.jupiter.api.Assertions.*;

class XpLevelPlacementTest {
    private final HudGroups groups = new HudGroups();

    private HudGroups.Frame normal(int width) {
        HudGroups.Frame frame = groups.new Frame();
        frame.add("health", LEFT, 0, 91, 12, 1);
        frame.add("food", RIGHT, 0, 91, 12, 1);
        frame.place(width, 270, 39, 39);
        return frame;
    }

    @Test void levelFourteenClearsBothRowsAndKeepsTwoPixelsPastIcon() {
        HudGroups.Frame frame = normal(480);
        assertEquals(335, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
        assertEquals(332, frame.box("food").left + frame.box("food").width);
        assertEquals(240, frame.box("food").bottom);
        assertEquals(0, frame.textClearance());
    }

    @Test void useCurrentFontAndDimensionsEvenWithReusedBoxes() {
        for (int width : new int[]{320, 321, 427, 480, 641}) {
            for (int n = 1; n <= 10; n++) {
                HudGroups.Frame frame = normal(width);
                int text = n * 6;
                assertEquals(width / 2 + 95, XpLevel.DEFAULT.place(frame, width, 270, text, 9, 1, 1, 0, 0).x);
            }
        }
        HudGroups.Frame frame = normal(320);
        assertEquals(125, XpLevel.DEFAULT.place(frame, 320, 270, 70, 9, 1, 1, 0, 0).x);
        assertEquals(255, XpLevel.DEFAULT.place(frame, 320, 270, 12, 12, 1, 1, 0, 0).x);
        assertEquals(154, XpLevel.DEFAULT.place(frame, 320, 269, 12, 9, 1, 1, 0, 0).x);
        XpLevel.Placement p = XpLevel.DEFAULT.place(frame, 320, 270, 12, 9, 2, .75F, 0, 0);
        assertEquals(255, p.x);
        assertEquals(.75F, p.scale);
        assertEquals(241, p.y);
    }

    @Test void blockedRightMirrorsAndBothBlockedPreserveNative() {
        for (int left : new int[]{91, 112}) {
            HudGroups.Frame frame = groups.new Frame();
            frame.add("left", LEFT, 0, left, 12, 1);
            frame.add("right", RIGHT, 0, 112, 12, 1);
            frame.place(480, 270, 39, 39);
            assertEquals(left == 91 ? 133 : 234, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
        }
    }

    @Test void exactAbsorptionLabelCanBlockTheLeftFallback() {
        HudGroups.Frame frame = groups.new Frame();
        frame.add("bonus", LEFT, 0, 80, 12, 1);
        frame.overflow("bonus", 0, 0, 30);
        frame.add("food", RIGHT, 0, 112, 12, 1);
        frame.place(480, 270, 39, 39);
        assertEquals(234, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
        assertEquals(159, frame.box("bonus").left);
    }

    @Test void overhangChangesWithoutMovingRowsOrInvalidatingThePositionCache() {
        groups.group("custom", BOTTOM_LEFT, UP, 200, -37);
        groups.assign("resource", "custom", null);
        for (int visualHeight : new int[]{9, 17, 9}) {
            HudGroups.Frame frame = groups.new Frame();
            frame.add("resource", RIGHT, 0, 80, 9, 1);
            frame.overflow("resource", (visualHeight - 9) / 2, (visualHeight - 9) / 2, 0);
            frame.place(480, 270, 39, 39);
            assertEquals(visualHeight == 9 ? 234 : 335, XpLevel.DEFAULT.place(frame, 480, 270, 12, 9, 1, 1, 0, 0).x);
            assertEquals(233, frame.box("resource").bottom);
        }
    }

    @Test void sideOverridesAndNativeFallbackDoNotRewritePreferences() {
        HudGroups.Frame f = normal(480);
        for (int direction : new int[]{-1, 1}) {
            XpLevel.Position side = direction == 1 ? XpLevel.Position.RIGHT : XpLevel.Position.LEFT;
            XpLevel xp = new XpLevel(side, 150, 12);
            assertEquals(side, xp.place(f, 480, 270, 18, 9, 2, .75F, 0, 0).side);
            XpLevel.Placement mirror = xp.place(f, 480, 270, 18, 9, 2, .75F, direction, 0);
            assertTrue(mirror.fallback);
            assertNotEquals(side, mirror.side);
            assertEquals(1.125F, mirror.scale);
            XpLevel.Placement blocked = xp.place(f, 480, 270, 18, 9, 2, .75F, direction, -direction);
            assertEquals(XpLevel.Position.VANILLA, blocked.side);
            assertEquals(235, blocked.y);
            assertEquals(1, blocked.scale);
            assertEquals(side, xp.place(f, 480, 270, 18, 9, 2, .75F, 0, 0).side);
        }
        assertEquals(XpLevel.Position.VANILLA, XpLevel.DEFAULT.place(normal(480), 480, 270, 12, 9, 2, .0075F, 0, 0).side);
        XpLevel vanilla = new XpLevel(XpLevel.Position.VANILLA, 75, -12);
        assertEquals(234, vanilla.place(f, 480, 270, 12, 9, 2, .75F, 0, 0).x);
    }

    @Test void physicalCenterAndMinSizeAtEveryScale() {
        for (int gui = 1; gui <= 4; gui++) {
            for (int size : new int[]{75, 100, 150}) {
                for (int offset : new int[]{-12, 0, 12}) {
                    XpLevel xp = new XpLevel(XpLevel.Position.AUTOMATIC, size, offset);
                    XpLevel.Placement p = xp.place(normal(481), 481, 270, 18, 9, gui, gui == 1 ? 1 : .75F, 0, 0);
                    assertEquals(XpLevel.Position.RIGHT, p.side);
                    assertEquals((243.5 + offset) * gui, (p.y + 3.5 * p.scale) * gui, .5001);
                    if (gui == 1) assertTrue(p.scale >= 1);
                    assertTrue(p.x - p.scale >= 334);
                }
            }
        }
    }
}

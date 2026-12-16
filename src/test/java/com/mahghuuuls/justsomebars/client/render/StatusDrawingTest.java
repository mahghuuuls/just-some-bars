package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.Presentation;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StatusDrawingTest {
    @Test void compactRowsReserveNoHeaderButRespectTallIconsAndWrappedText() {
        assertEquals(12, StatusDrawing.rowHeight(12, 9, 0, false));
        assertEquals(22, StatusDrawing.rowHeight(12, 22, 10, false));
        assertEquals(30, StatusDrawing.rowHeight(12, 9, 30, false));
        assertEquals(32, StatusDrawing.rowHeight(12, 22, 10, true));
    }

    @Test void iconsShareTheNearestPhysicalPixelAtEveryScale() {
        assertEquals(3, MeterDrawing.iconInsetPixels(12, 9, 2));
        assertEquals(2, MeterDrawing.iconInsetPixels(12, 9, 1));
        for (int scale = 1; scale <= 4; scale++) {
            for (int height = 9; height <= 20; height++) {
                for (int size = 1; size <= height; size++) {
                    int above = MeterDrawing.iconInsetPixels(height, size, scale);
                    int below = (height - size) * scale - above;
                    assertEquals((height - size) * scale % 2, above - below);
                }
            }
        }
    }

    @Test void oversizedIconStaysInsideTheRowWithZeroGap() {
        for (int icon : new int[]{13, 14, 21, 22}) {
            int height = StatusDrawing.rowHeight(12, icon, 0, false);
            int barTop = height - (height - 12) / 2 - 12;
            for (int scale = 1; scale <= 4; scale++) {
                int iconTop = barTop * scale + MeterDrawing.iconInsetPixels(12, icon, scale);
                assertEquals(0, iconTop);
                assertEquals(height * scale, iconTop + icon * scale);
            }
        }
    }

    @Test void itemAndTextureUseTheSameIconSlot() {
        Presentation.Spec spec = new Presentation().get("test:mana");
        for (Entry.Side side : Entry.Side.values()) {
            Entry entry = new Entry("test:mana", "Mana", null, EnumSet.allOf(Entry.Mode.class),
                    Entry.Mode.INSIDE, side, 0, 0xffffff, 10);
            Reading r = Reading.resource(10, 20);
            MeterPlan item = new MeterPlan(entry, r, spec, 2, 160, 9, String::length, false, true);
            MeterPlan plain = new MeterPlan(entry, r, spec, 2, 160, 9, String::length);
            assertEquals(91, item.outerWidth);
            assertEquals(80, plain.outerWidth);
            assertEquals(plain.labelOffset, item.labelOffset);
            assertEquals(9, item.iconSize);
        }
    }
}

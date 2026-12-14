package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.core.BarColors.Ramp;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.mahghuuuls.justsomebars.api.v1.Registration.Result.*;
import static com.mahghuuuls.justsomebars.api.v1.Style.Kind.*;
import static com.mahghuuuls.justsomebars.core.BarColors.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

class BarColorsTest {
    private static final String MANA = "test:mana";
    private static final String HEALTH = "justsomebars:health";
    private final StyleBook book = new StyleBook();

    @Test void textureChangesNeverClearOtherLayers() {
        assertEquals(StyleBook.CLASSIC, book.selected(FILL, MANA));
        assertEquals(StyleBook.CLASSIC, book.selected(FRAME, HEALTH));
        assertEquals(5, book.available(FILL).size());
        assertEquals(4, book.available(FRAME).size());
        BarColors colors = new BarColors(Ramp.solid(0x80ee00ff), 0x55884422, 0x660088ff, 0xaa44ff77);
        book.colors(MANA, colors);
        book.global(FILL, "justsomebars:flat");
        book.global(FRAME, "justsomebars:minimal");
        book.select(FILL, MANA, "justsomebars:glossy");
        book.select(FRAME, MANA, "justsomebars:rpg");
        book.global(FRAME, StyleBook.CLASSIC);
        book.global(FILL, "justsomebars:smooth");
        assertEquals("justsomebars:glossy", book.selected(FILL, MANA));
        assertEquals("justsomebars:rpg", book.selected(FRAME, MANA));
        assertEquals("justsomebars:smooth", book.selected(FILL, HEALTH));
        book.select(FILL, MANA, null);
        book.select(FRAME, MANA, null);
        assertEquals("justsomebars:smooth", book.selected(FILL, MANA));
        assertEquals(StyleBook.CLASSIC, book.selected(FRAME, MANA));
        assertSame(colors, book.colors(MANA));
        assertSame(BarColors.DEFAULT, book.colors(HEALTH));
        assertEquals(0x80ee00ff, colors.fill.sample(1, 20, 12, .6));
    }

    @Test void rejectsBadOrDuplicateRegistrations() {
        List<String> errors = new ArrayList<>();
        Style fill = new Style(FILL, "test:foil", "Foil", "test:foil.png");
        assertEquals(ACCEPTED, book.register("one", fill, errors::add));
        assertEquals(DUPLICATE, book.register("two", new Style(FILL, fill.id, "X", "two:x.png"), errors::add));
        assertTrue(errors.get(0).contains("one") && errors.get(0).contains("two"));
        assertSame(fill, book.find(FILL, fill.id));
        assertTrue(book.available(FILL).contains(fill));
        for (String path : new String[]{null, "no_domain", "test:../x.png", "test:/x.png", "test:x.jpg"}) {
            assertEquals(INVALID, book.register("three", new Style(FRAME, "test:bad", "Bad", path), errors::add));
        }
        assertEquals(INVALID, book.register("other", new Style(FILL, StyleBook.CLASSIC, "X", "other:x.png"), errors::add));
    }

    @Test void fixedSpansTheTrackAndStretchedSpansTheVisiblePart() {
        double[] stops = {0, .5, 1};
        int[] colors = {0xffff0000, 0xffffff00, 0xff00ff00};
        Ramp fixed = Ramp.spatial(stops, colors);
        Ramp stretch = new Ramp(STRETCHED, false, stops, colors);
        assertEquals(FIXED, fixed.mode);
        assertEquals(colors[0], fixed.sample(0, 101, 51, .5));
        assertEquals(colors[1], fixed.sample(50, 101, 51, .5));
        assertEquals(colors[2], stretch.sample(50, 101, 51, .5));
        assertEquals(colors[0], stretch.sample(0, 101, 1, .01));
        for (int x = 0; x < 101; x++) assertEquals(fixed.sample(x, 101, 101, 1), stretch.sample(x, 101, 101, 1));
    }

    @Test void dynamicUsesRawNormalizedValueAndSupportsAbruptStops() {
        double[] stops = {.2, .5};
        int[] colors = {0x00ff0000, 0xfffffe00};
        Ramp stepped = new Ramp(DYNAMIC, true, stops, colors);
        Ramp smooth = new Ramp(DYNAMIC, false, stops, colors);
        colors[0] = 0;
        stops[0] = 0;
        assertEquals(0x00ff0000, stepped.sample(0, 100, 35, .35));
        assertEquals(0xfffffe00, stepped.sample(0, 100, 50, LabelFormat.fraction(Reading.scaled(0, -100, 100))));
        assertEquals(0x80ff7f00, smooth.sample(0, 100, 35, .35));
        assertEquals(smooth.sample(0, 100, 35, .35), smooth.sample(34, 100, 35, .35));
        assertThrows(IllegalArgumentException.class, () -> Ramp.spatial(new double[]{0, 0}, colors));
        assertThrows(IllegalArgumentException.class, () -> Ramp.spatial(new double[]{0, Double.NaN}, colors));
    }
}

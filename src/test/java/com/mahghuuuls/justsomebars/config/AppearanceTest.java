package com.mahghuuuls.justsomebars.config;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Feedback;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.core.BarColors;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.DefenseOwnership;
import com.mahghuuuls.justsomebars.core.FeedbackSample;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class AppearanceTest {
    @TempDir Path dir;
    private static final String M = "pool:mana";
    private static final Entry MANA = new Entry(M, "Mana", null, EnumSet.allOf(Entry.Mode.class),
            Entry.Mode.INSIDE, Entry.Side.RIGHT, 1, 0x112233, 5, true);
    private final SurvivalLayout live = new SurvivalLayout();

    private LayoutDraft open() {
        HudFiles files = new HudFiles(dir, message -> fail(message));
        files.load().apply(live);
        return new LayoutDraft(files);
    }

    @Test void styleOverridesAreIndependentAndSurviveRestart() throws IOException {
        LayoutDraft d = open();
        d.set(M, "fill", null);
        d.set(null, "frame", null);
        assertFalse(d.canUndo());
        d.set(null, "fill", "justsomebars:flat");
        d.set(M, "fill", "justsomebars:glossy");
        d.set(null, "fill", "justsomebars:smooth");
        d.set(M, "frame", "art:rail");
        d.set(M, "mode", "SEGMENTED");
        d.set(M, "text", "#80223344");
        assertEquals("justsomebars:classic", live.styles.selected(Kind.FILL, M));
        d.apply(live);
        d = open();
        assertEquals("justsomebars:glossy", d.preview.styles.selected(Kind.FILL, M));
        d.set(M, "fill", null);
        assertEquals("justsomebars:smooth", d.preview.styles.selected(Kind.FILL, M));
        assertEquals("art:rail", d.preview.styles.selected(Kind.FRAME, M));
        assertEquals(Entry.Mode.SEGMENTED, d.preview.presentation.get(M).mode);
        assertEquals(0x80223344, d.preview.styles.colors(M).text);
        d.undo();
        assertTrue(d.personal(M, "fill"));
    }

    @Test void stopsSwitchDirectionAndDynamicThresholds() throws IOException {
        LayoutDraft d = open();
        d.set(M, "stops", "0=#FF0000,50=#FFFF00,100=#00FF00");
        d.set(M, "tint", "FIXED");
        assertEquals(0xffffff00, d.preview.styles.colors(M).fill.sample(50, 101, 51, 0.5));
        assertEquals(0xffff8000, d.preview.styles.colors(M).fill.sample(25, 101, 51, 0.5));
        d.set(M, "tint", "STRETCHED");
        assertEquals(0xff00ff00, d.preview.styles.colors(M).fill.sample(50, 101, 51, 0.5));
        d.set(M, "tint", "DYNAMIC");
        d.set(M, "stepped", "true");
        d.apply(live);
        open();
        BarColors.Ramp ramp = live.styles.colors(M).fill;
        assertEquals(0xffff0000, ramp.sample(3, 101, 50, 0.49));
        assertEquals(0xffffff00, ramp.sample(3, 101, 50, 0.5));
        assertThrows(IllegalArgumentException.class, () -> new ColorStops("0=#FFFF00,0=#FFFFFF"));
    }

    @Test void presetDoesNotEraseIndividualChoices() throws IOException {
        LayoutDraft d = open();
        d.set(M, "intensity", "60");
        d.set(M, "trail", "true");
        d.set(M, "holdMs", "400");
        d.set(M, "durationMs", "200");
        d.set(M, "trailColor", "#112233");
        d.set(M, "trailOpacity", "75");
        d.set(null, "feedback", "OFF");
        d.apply(live);
        d = open();
        Reading value = Reading.resource(50, 100);
        assertEquals(0, new FeedbackSample(d.preview, MANA, value, null, 0).frame(100).effects.opacity);
        assertEquals(0, new FeedbackSample(d.preview, MANA, value, Feedback.Effect.FLASH, 0).frame(0).highlight);
        d.set(null, "feedback", "NORMAL");
        FeedbackSample loss = new FeedbackSample(d.preview, MANA, value, null, 0);
        assertEquals(0.75F, loss.frame(300).effects.opacity);
        assertEquals(0x112233, loss.frame(300).effects.color);
        assertEquals(0.75, loss.frame(500).effects.edge);
        assertEquals(0, loss.frame(600).effects.opacity);
        assertEquals(0.6F, new FeedbackSample(d.preview, MANA, value, Feedback.Effect.FLASH, 0).frame(0).highlight);
        d.set(M, "flash", "false");
        assertEquals(0, new FeedbackSample(d.preview, MANA, value, Feedback.Effect.FLASH, 0).frame(0).highlight);
    }

    @Test void timingAndColorPreserveProviderRecommendations() throws IOException {
        LayoutDraft d = open();
        d.set(M, "holdMs", "450");
        d.set(M, "trailColor", "#112233");
        d.apply(live);
        d = open();
        assertFalse(d.preview.effects.trailEnabled(M, false));
        assertTrue(d.preview.effects.trailEnabled(M, true));
        d.set(M, "trail", "false");
        assertFalse(d.preview.effects.trailEnabled(M, true));
        d.set(M, "trail", null);
        assertTrue(d.preview.effects.trailEnabled(M, true));
        assertFalse(d.preview.effects.trailEnabled(M, false));
    }

    @Test void zeroIsNotAMissingAttribute() {
        LayoutDraft d = open();
        d.set("justsomebars:armor", "always", "true");
        d.set("justsomebars:toughness", "always", "true");
        DefenseFrame f = DefenseOwnership.resolve(true, true, DefenseOwnership.Shield.HIDDEN, false, false)
                .project(new DefenseFrame(0D, null), d.preview);
        assertEquals(0D, f.armor.doubleValue());
        assertNull(f.toughness);
    }
}

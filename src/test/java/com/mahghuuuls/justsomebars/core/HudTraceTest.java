package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;
import com.mahghuuuls.justsomebars.config.DiagnosticReport;
import com.mahghuuuls.justsomebars.config.HudFiles;
import com.mahghuuuls.justsomebars.config.LayoutDraft;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class HudTraceTest {
    private final ProviderRegistry registry = new ProviderRegistry(() -> true, name -> null, (message, cause) -> {});
    private final SurvivalLayout layout = new SurvivalLayout();
    private final Entry stamina = new Entry("jass:stamina", "name", null, EnumSet.allOf(Entry.Mode.class),
            Entry.Mode.INSIDE, Entry.Side.RIGHT, 10, 0xffffff, 5, true, true);

    private HudTrace.Row capture() {
        registry.capture(layout);
        SurvivalLayout.Stack stack = layout.begin(39, null, false, 20, 300);
        stack.start(39, 39, () -> 91);
        registry.place(stack, row -> 80);
        stack.finish(320, 240);
        registry.draw(row -> {});
        HudTrace trace = new HudTrace();
        registry.observe(trace, layout);
        trace.finish(stack.frame);
        return trace.rows.get(stamina.id);
    }

    @Test void observedSpaceComesFromTheSameFrameWithoutResampling() {
        AtomicInteger reads = new AtomicInteger();
        Registration handle = registry.accept("jass", stamina, () -> {
            reads.incrementAndGet();
            return Reading.resource(100, 100);
        });
        HudTrace.Row first = capture();
        assertEquals(1, reads.get());
        assertEquals("100 / 100", first.amount());
        assertEquals(HudTrace.Reason.FULL, first.reason);
        assertTrue(first.reserved);
        layout.spacing(SurvivalLayout.Spacing.COMPACT);
        HudTrace.Row second = capture();
        assertFalse(second.reserved);
        assertEquals(HudTrace.Reason.FULL, second.reason);
        assertEquals(2, reads.get());
        handle.release();
        assertNull(capture());
    }

    @Test void staleAndFailedReadingsNeverReuseOldValues() {
        AtomicInteger reads = new AtomicInteger();
        Registration handle = registry.accept("jass", stamina, () -> {
            switch (reads.incrementAndGet()) {
                case 1: return Reading.resource(5, 10);
                case 2: return Reading.PENDING;
                case 3: return Reading.ABSENT;
                default: throw new IllegalStateException("private");
            }
        });
        assertEquals(HudTrace.Reason.UNKNOWN, capture().reason);
        HudTrace.Row pending = capture();
        assertEquals(HudTrace.Reason.PENDING, pending.reason);
        assertSame(Reading.PENDING, pending.value);
        assertEquals(Registration.Display.BARS, pending.requested);
        assertEquals(Registration.Display.ORIGINAL, pending.owner);
        assertEquals(handle.display(), pending.owner);
        HudTrace.Row absent = capture();
        assertEquals(HudTrace.Reason.ABSENT, absent.reason);
        assertSame(Reading.ABSENT, absent.value);
        assertEquals(handle.display(), absent.owner);
        HudTrace.Row row = capture();
        assertEquals(HudTrace.Reason.READ_FAILED, row.reason);
        assertSame(Reading.ABSENT, row.value);
        assertFalse(row.reserved);
        assertEquals(handle.display(), row.owner);
        assertEquals(HudTrace.Rule.UNKNOWN, row.rule);
    }

    @Test void registryInventoryNeedsNoPlayerAndProjectionMatchesDraw() {
        AtomicInteger calls = new AtomicInteger();
        Registration handle = registry.accept("jass", stamina, () -> {
            calls.incrementAndGet();
            return Reading.resource(65, 100);
        });
        HudTrace menu = new HudTrace();
        registry.inventory(menu);
        menu.missing(stamina.id);
        assertEquals(HudTrace.Reason.NO_FRAME, menu.rows.get(stamina.id).reason);
        assertTrue(menu.rows.get(stamina.id).registered);
        assertEquals(0, calls.get());
        registry.capture(layout);
        SurvivalLayout.Stack stack = layout.begin(39, null, false, 20, 300);
        stack.start(39, 39, () -> 91);
        registry.place(stack, row -> 80, row -> row.sample(Reading.resource(25, 100), MeterEffects.Frame.NONE));
        stack.finish(320, 240);
        HudTrace trace = new HudTrace();
        registry.draw(row -> {
            assertEquals(25, row.reading.value);
            trace.drawn(row.entry.id);
            handle.release();
        }, trace, layout);
        trace.finish(stack.frame);
        HudTrace.Row observed = trace.rows.get(stamina.id);
        assertEquals(25, observed.value.value);
        assertEquals(HudTrace.Reason.DRAWN, observed.reason);
        assertEquals(1, calls.get());
        assertNull(capture());
    }

    @Test void reportIsBuiltOnlyFromAllowedFields(@TempDir Path directory) {
        LayoutDraft draft = new LayoutDraft(new HudFiles(directory, message -> fail(message)));
        String secret = "PlayerX 12345678-1234-1234-1234-123456789123 192.0.2.1:25565 C:/Users/Private";
        HudTrace trace = new HudTrace();
        trace.record("jass:stamina", "jass", Reading.resource(314159, 500000),
                Registration.Display.BARS, HudTrace.Rule.HIDE_FULL, HudTrace.Reason.DRAWN);
        trace.record("bad:" + secret, secret, Reading.ABSENT, null, HudTrace.Rule.UNKNOWN, HudTrace.Reason.READ_FAILED);
        trace.missing("other:PlayerX");
        Map<String, String> installed = new HashMap<>();
        installed.put("jass", "1.2.3");
        installed.put("other", "192.0.2.1");
        installed.put(secret, secret);
        AtomicReference<String> sink = new AtomicReference<>();
        DiagnosticReport.copy(trace, draft, installed, Arrays.asList("player.json.entries.x.color invalid " + secret,
                secret, "pack.json.global." + secret), false, sink::set);
        String result = sink.get();
        for (String token : secret.split(" ")) assertFalse(result.contains(token));
        assertFalse(result.contains("314159"));
        assertFalse(result.contains("192.0.2.1"));
        assertTrue(result.contains("jass 1.2.3 stamina"));
        assertTrue(result.contains("color"));
        assertTrue(result.contains("READ_FAILED"));
        assertTrue(result.contains("NOT_REGISTERED"));
    }
}

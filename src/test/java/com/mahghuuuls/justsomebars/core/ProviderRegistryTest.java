package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.JustSomeBars;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Hud;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static com.mahghuuuls.justsomebars.api.v1.Registration.Display.*;
import static com.mahghuuuls.justsomebars.api.v1.Registration.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class ProviderRegistryTest {
    private boolean current = true;
    private Double attribute;
    private final List<String> errors = new ArrayList<>();
    private final ProviderRegistry registry = new ProviderRegistry(() -> current,
            name -> name.equals("generic.armor") ? attribute : null, (message, cause) -> errors.add(message));

    private Entry entry(String id) {
        return new Entry(id, "Mana", null, EnumSet.allOf(Entry.Mode.class), Entry.Mode.INSIDE,
                Entry.Side.RIGHT, 10, 0x3311ee, 5);
    }

    private List<ProviderRow> pass() {
        List<ProviderRow> rows = new ArrayList<>();
        registry.capture();
        registry.draw(rows::add);
        return rows;
    }

    @Test void publicContractRejectsBeforeInitAndUsesLiveAttributes() {
        Entry armor = entry("sample:armor");
        assertEquals(1, JustSomeBars.generation());
        assertEquals(NOT_READY, Hud.register(1, "test", armor, () -> Reading.ABSENT).result());
        registry.start();
        assertEquals(INCOMPATIBLE, Hud.attribute(2, "test", armor, "generic.armor").result());
        assertEquals(INVALID, Hud.attribute(1, "test", armor, "generic.armor", 1D, 1D).result());
        Registration handle = Hud.attribute(1, "test", armor, "generic.armor", 0D, 12D);
        assertEquals(ACCEPTED, handle.result());
        assertTrue(pass().isEmpty());
        attribute = 4D;
        assertEquals(4, pass().get(0).reading.value);
        attribute = 6D;
        assertEquals(50, PlanFixture.measure(pass().get(0)).fill);
        attribute = 4D;
        assertEquals(4, pass().get(0).reading.value);
        attribute = null;
        assertTrue(pass().isEmpty());
        assertEquals(ORIGINAL, handle.display());
        handle.release();
    }

    @Test void onlyCurrentRegistrantCanReleaseAndOnlyOnClientThread() {
        Entry mana = entry("sample:mana");
        assertEquals(WRONG_THREAD, CompletableFuture.supplyAsync(() ->
                registry.accept("background", mana, () -> Reading.ABSENT).result()).join());
        assertEquals(INVALID, registry.accept("bad", entry("no namespace"), () -> Reading.ABSENT).result());
        Registration first = registry.accept("alpha", mana, () -> Reading.resource(0, 50));
        Registration second = registry.accept("beta", mana, () -> fail("duplicate sampled"));
        assertEquals(DUPLICATE, second.result());
        assertTrue(errors.stream().anyMatch(s -> s.contains("alpha") && s.contains("beta")));
        second.release();
        assertEquals(ORIGINAL, first.display());
        assertEquals(0, pass().get(0).reading.value);
        assertEquals(BARS, first.display());
        assertEquals(ORIGINAL, second.display());
        current = false;
        assertEquals(ORIGINAL, first.display());
        assertTrue(pass().isEmpty());
        current = true;
        assertEquals(ORIGINAL, first.display());
        first.release();
        Registration next = registry.accept("gamma", mana, () -> Reading.number(7));
        first.release();
        assertEquals(7, pass().get(0).reading.value);
        assertEquals(BARS, next.display());
    }

    @Test void freezesOneSampleAndDefersMidFrameChanges() {
        AtomicInteger calls = new AtomicInteger();
        Registration handle = registry.accept("test", entry("t:mana"), () -> Reading.number(calls.incrementAndGet()));
        registry.capture();
        handle.release();
        registry.accept("test", entry("t:mana"), () -> Reading.number(9));
        assertEquals(BARS, handle.display());
        List<Double> drawn = new ArrayList<>();
        registry.draw(row -> drawn.add(row.reading.value));
        assertEquals(java.util.Collections.singletonList(1D), drawn);
        assertEquals(ORIGINAL, handle.display());
        assertEquals(9, pass().get(0).reading.value);
        assertEquals(1, calls.get());
    }

    @Test void stableOrderAndFreshCountdownSurviveRegistryChanges() {
        AtomicInteger time = new AtomicInteger(12);
        Registration countdown = registry.accept("t", entry("t:time"), () -> Reading.number(time.getAndDecrement()));
        registry.accept("t", entry("t:percent"), () -> Reading.scaled(42, 0, 100));
        List<ProviderRow> initial = pass();
        assertEquals("t:percent", initial.get(0).entry.id);
        assertEquals(12, initial.get(1).reading.value);
        assertEquals(11, pass().get(1).reading.value);
        registry.accept("t", entry("t:charges"), () -> Reading.resource(3, 5));
        List<ProviderRow> added = pass();
        assertEquals(3, added.size());
        assertEquals("t:charges", added.get(0).entry.id);
        assertEquals(60, PlanFixture.measure(added.get(0)).fill);
        countdown.release();
        assertEquals(2, pass().size());
        registry.clearFrame();
        assertNull(registry.snapshot("t:charges"));
    }

    @Test void recoversFromMissingAndFaultyReadingsWithoutAffectingNeighbors() {
        AtomicInteger calls = new AtomicInteger();
        Registration h = registry.accept("a", entry("t:a"), () -> {
            switch (calls.incrementAndGet()) {
                case 1: return Reading.PENDING;
                case 2: return Reading.ABSENT;
                case 3: case 4: throw new NoClassDefFoundError("optional");
                default: return Reading.scaled(0, -100, 100);
            }
        });
        registry.accept("b", entry("t:b"), () -> Reading.number(-6));
        for (int i = 0; i < 4; i++) {
            List<ProviderRow> rows = pass();
            assertEquals(1, rows.size());
            assertSame(i == 0 ? Reading.PENDING : i == 1 ? Reading.ABSENT : null, registry.snapshot("t:a"));
            assertEquals(i + 1, calls.get());
            assertEquals(Entry.Mode.VALUE, PlanFixture.measure(rows.get(0)).mode);
            assertEquals(ORIGINAL, h.display());
        }
        assertEquals(1, errors.size());
        ProviderRow signed = pass().get(0);
        assertEquals(Reading.Range.DISPLAY, signed.reading.range);
        assertEquals(50, PlanFixture.measure(signed).fill);
        assertEquals(BARS, h.display());
        registry.capture();
        registry.draw(row -> { if (row.entry.id.equals("t:a")) throw new IllegalArgumentException(); });
        assertEquals(ORIGINAL, h.display());
        assertEquals("t:b", pass().get(0).entry.id);
        assertThrows(IllegalArgumentException.class, () -> Reading.resource(1, 0));
        assertThrows(IllegalArgumentException.class, () -> Reading.number(Double.NaN));
    }
}

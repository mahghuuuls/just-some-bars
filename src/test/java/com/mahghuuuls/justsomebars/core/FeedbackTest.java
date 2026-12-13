package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Feedback;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.mahghuuuls.justsomebars.api.v1.Registration.Display.*;
import static com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset.*;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackTest {
    private long now;
    private Object session = new Object();
    private boolean gui = true;
    private double balance = 100;
    private final ProviderRegistry registry = new ProviderRegistry(() -> gui && session != null, x -> null,
            (message, cause) -> {}, () -> session, () -> now);
    private final Registration mana = register("test:mana", 1);
    private final Feedback signal = mana.feedback();

    private Registration register(String id, int order) {
        Entry entry = new Entry(id, "Pool", null, EnumSet.allOf(Entry.Mode.class),
                Entry.Mode.INSIDE, Entry.Side.RIGHT, order, 0x3388ee, 5, true);
        return registry.accept("test", entry, () -> Reading.resource(balance, 100));
    }

    private List<ProviderRow> frame(long time) {
        now = time;
        registry.capture();
        List<ProviderRow> rows = new ArrayList<>();
        registry.draw(rows::add);
        return rows;
    }

    private ProviderRow at(long time) {
        return frame(time).get(0);
    }

    @Test void freshAttemptsConsumeIdentityIndependentlyOfInterval() {
        Feedback stamina = register("test:stamina", 2).feedback();
        assertEquals(0, at(0).opacity);
        assertEquals(BARS, mana.display());
        assertFalse(signal.confirmedShortage(-1));
        assertTrue(signal.confirmedShortage(0));
        assertEquals(1, at(0).highlight);
        assertTrue(at(299).highlight > 0);
        assertEquals(0, at(300).opacity);
        assertTrue(signal.confirmedShortage(1));
        assertTrue(stamina.confirmedShortage(0));
        List<ProviderRow> rows = frame(300);
        assertEquals(0, rows.get(0).opacity);
        assertEquals(1, rows.get(1).highlight);
        now = 749;
        assertTrue(signal.confirmedShortage(2));
        assertEquals(0, at(749).opacity);
        now = 750;
        assertFalse(signal.confirmedShortage(2));
        assertFalse(signal.confirmedShortage(0));
        assertEquals(0, at(750).opacity);
        assertTrue(signal.confirmedShortage(3));
        assertEquals(1, at(750).highlight);
        assertEquals(0, at(1050).opacity);
        assertEquals(0, at(1501).opacity);
    }

    @Test void sessionIsIndependentOfGuiAndBoundToRegistration() {
        assertFalse(register("test:mana", 2).feedback().confirmedShortage(3));
        assertFalse(CompletableFuture.supplyAsync(() -> signal.confirmedShortage(3)).join());
        gui = false;
        assertTrue(signal.confirmedShortage(3));
        assertTrue(frame(50).isEmpty());
        gui = true;
        assertTrue(at(60).highlight > 0);
        assertFalse(mana.feedback().confirmedShortage(3));
        session = new Object();
        assertFalse(signal.confirmedShortage(4));
        assertEquals(0, at(80).opacity);
        Feedback next = mana.feedback();
        assertTrue(next.confirmedShortage(0));
        assertEquals(1, at(80).highlight);
        mana.release();
        Registration replacement = register("test:mana", 1);
        assertFalse(next.confirmedShortage(5));
        assertEquals(0, at(100).opacity);
        session = null;
        assertSame(Feedback.NONE, replacement.feedback());
    }

    @Test void balanceAndSuccessfulSpendingNeverImplyRefusal() {
        balance = 1;
        assertEquals(0, at(0).highlight);
        balance = 0;
        assertEquals(0, at(10).highlight);
        balance = 100;
        assertEquals(1, at(20).opacity);
        assertEquals(0.5F, at(170).opacity);
        assertEquals(0, at(320).opacity);
        signal.confirmedShortage(1);
        assertEquals(1, at(330).opacity);
        balance = 10;
        assertEquals(1, at(450).opacity);
        assertEquals(1, at(620).opacity);
        assertEquals(0, at(620).highlight);
    }

    @Test void disabledAndOriginalNeverRevealAndOffNeverQueues() {
        for (Registration.Display choice : new Registration.Display[]{HIDDEN, ORIGINAL}) {
            registry.configure("test:mana", new FeedbackPolicy(choice, true, true, true, true, 1));
            assertTrue(signal.confirmedShortage(now));
            assertTrue(frame(now + 10).isEmpty());
            assertEquals(choice, mana.display());
        }
        registry.configure("test:mana", null);
        registry.preset(OFF);
        assertTrue(signal.confirmedShortage(100));
        assertEquals(0, at(50).opacity);
        registry.preset(NORMAL);
        assertFalse(signal.confirmedShortage(100));
        assertEquals(0, at(51).opacity);
        assertTrue(signal.confirmedShortage(101));
        assertEquals(1, at(51).highlight);
        registry.preset(OFF);
        assertEquals(0, at(60).opacity);
        registry.preset(NORMAL);
        assertEquals(0, at(61).opacity);
    }

    @Test void cosmeticFlashRequiresVisibilityAndIsSeparateFromConfirmedRefusals() {
        assertTrue(signal.request(Feedback.Effect.FLASH));
        assertEquals(0, at(0).opacity);
        balance = 70;
        assertEquals(0, at(10).highlight);
        assertTrue(signal.request(Feedback.Effect.FLASH));
        assertEquals(1, at(10).highlight);
        assertEquals(0.5F, at(160).highlight);
        assertEquals(0, at(310).highlight);
        assertEquals(1, at(310).opacity);
        assertTrue(signal.confirmedShortage(0));
        assertEquals(1, at(310).highlight);
        assertEquals(0, at(610).highlight);
        assertTrue(signal.request(Feedback.Effect.FLASH));
        assertEquals(1, at(610).highlight);
        assertFalse(signal.confirmedShortage(0));
    }

    @Test void presetsAttenuateWithoutChangingEntryPreferences() {
        registry.preset(REDUCED);
        signal.confirmedShortage(0);
        assertEquals(0.35F, at(0).highlight);
        registry.configure("test:mana", new FeedbackPolicy(BARS, false, false, true, true, 0.5F));
        registry.preset(NORMAL);
        assertFalse(signal.request(Feedback.Effect.FLASH));
        assertTrue(signal.request(Feedback.Effect.PULSE));
        assertEquals(0, at(0).highlight);
        assertEquals(0.5F, at(300).highlight);
        assertEquals(0, at(600).highlight);
        assertTrue(signal.request(Feedback.Effect.FADE));
        assertEquals(0.6F, at(750).opacity, 0.001F);
        assertEquals(1, at(900).opacity);
        signal.confirmedShortage(1);
        assertEquals(0, at(900).highlight);
        assertEquals(1, at(900).opacity);
        registry.preset(OFF);
        assertFalse(signal.request(Feedback.Effect.PULSE));
    }
}

package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.core.*;
import com.mahghuuuls.statusworks.api.client.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StatusBoardTest {
    private final StatusKey key = StatusKey.of(StatusKey.Kind.POOL, "demo:pool");
    private final SurvivalLayout layout = new SurvivalLayout();
    private final Object session = new Object();
    private boolean ready, restricted;
    private int calls;
    private final StatusBoard board = new StatusBoard(new StatusBoard.Source() {
        public boolean ready() { return ready; }
        public void clear() {}
        public void list(Map<String, StatusBoard.Definition> catalog) {
            if (restricted) return;
            catalog.put(key.key, new StatusBoard.Definition(key, "Burning Moon", null, null, 0, false));
        }
        public StatusBoard.State state(StatusKey k) {
            return !restricted && key.id.equals(k.id) ? StatusBoard.State.ABSENT : StatusBoard.State.UNAVAILABLE;
        }
        public void grant(Collection<StatusBoard.Definition> selected, Map<String,List<StatusBoard.Value>> out,
                          java.util.function.BiConsumer<String, Throwable> failure) {
            assertEquals(1, selected.size());
            assertEquals(key.key, selected.iterator().next().key.key);
            calls++;
            out.put(key.key, Collections.singletonList(new StatusBoard.Value(Reading.resource(0,10), "Moon")));
        }
    }, "");

    private void frame() {
        board.refresh(session, true);
        board.capture(layout);
    }

    @Test void onlyExplicitAndPermittedSelectionsAreRequested() {
        frame();
        assertEquals(StatusBoard.State.PENDING, board.state(key));
        ready = true;
        frame();
        assertTrue(board.rows().isEmpty());
        assertEquals(StatusBoard.State.ABSENT, board.state(key));
        StatusKey secret = StatusKey.of(StatusKey.Kind.POOL,"demo:private");
        layout.selections.add(secret.key);
        frame();
        assertEquals(StatusBoard.State.UNAVAILABLE, board.state(secret));
        assertEquals(0,calls);
        layout.selections.add(key.key);
        frame();
        assertEquals(0,board.rows().get(key.key).get(0).reading.value);
        layout.setOwner(key.key, Display.ORIGINAL);
        frame();
        assertTrue(board.rows().isEmpty());
        assertEquals(1,calls);
        layout.setOwner(key.key, Display.HIDDEN);
        frame();
        assertEquals(2,calls);
        layout.selections.remove(key.key);
        frame();
        assertEquals(2,calls);
        board.refresh(null,true);
        assertTrue(board.definitions().isEmpty());
    }

    @Test void failureReleasesNextPassAndConnectionChangeClearsFailure() {
        ready = true;
        layout.selections.add(key.key);
        frame();
        board.fail(key.key,new IllegalStateException("synthetic"));
        frame();
        assertEquals(1,calls);
        board.refresh(new Object(),true);
        board.capture(layout);
        assertEquals(2,calls);
    }

    @Test void changedPermissionOnRejoinPreventsSavedSelectionFromTakingOver() {
        ready = true;
        layout.selections.add(key.key);
        frame();
        assertEquals(1, calls);
        board.refresh(null, true);
        restricted = true;
        board.refresh(new Object(), true);
        board.capture(layout);
        assertEquals(StatusBoard.State.UNAVAILABLE, board.state(key));
        assertTrue(board.definitions().isEmpty());
        assertTrue(board.rows().isEmpty());
        assertEquals(1, calls);
        assertTrue(layout.selections.contains(key.key));
    }

    @Test void kindAndIdRemainDistinctAndSearchUsesNames() {
        StatusKey mark = StatusKey.of(StatusKey.Kind.MARK, "demo:pool");
        assertNotEquals(key.key, mark.key);
        assertEquals(mark.id, StatusKey.parse(mark.key).id);
        assertTrue(key.matches("Burning Moon", "burn MOON demo:"));
        assertFalse(key.matches("Burning Moon", "mark"));
        assertNull(StatusKey.parse("justsomebars:sw/pool/"));
        assertNull(StatusKey.of(StatusKey.Kind.POOL, "invalid id"));
    }

    private static <T> T proxy(Class<T> type, Map<String,Object> values) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (obj,m,args) -> {
            if (!values.containsKey(m.getName())) throw new AssertionError(m.getName());
            return values.get(m.getName());
        }));
    }

    private StatusBoard.Value project(String kind, Object... values) {
        Map<String,Object> map = new HashMap<>();
        map.put("ref", EntryRef.of(kind,"demo:test"));
        map.put("showAmount",true);
        map.put("showCount",true);
        map.put("showTime",true);
        map.put("remaining",-1);
        map.put("paused",false);
        for (int i=0;i<values.length;i+=2) map.put((String) values[i],values[i+1]);
        return StatusworksSource.project("Test", proxy(EntryDefinition.class,map), proxy(PlayerEntry.class,map),2);
    }

    @Test void knownTotalOnlyAndNoInventedCountdown() {
        Reading timed = project("cooldown","remaining",100,"total",400).reading;
        assertEquals(5,timed.value);
        assertEquals(0.25,LabelFormat.fraction(timed));
        assertEquals(Reading.Range.NONE,project("cooldown","remaining",100,"total",-1).reading.range);
        assertNull(project("cooldown","showTime",false).reading);
        assertNull(project("pool","showAmount",false).reading);
        assertEquals(0,project("pool","amount",0.0,"capacity",6.0).reading.value);
    }

    @Test void separateStackLimitAndTime() {
        StatusBoard.Value v = project("status","count",3,"maxCount",5,"remaining",100);
        assertEquals(3,v.reading.value);
        assertEquals(5,v.reading.high);
        assertTrue(v.caption.contains("5s"));
        assertFalse(v.needsLabel);
        assertFalse(v.compact.contains("5s"));
        assertEquals(Reading.Range.NONE,project("status","count",2,"maxCount",-1).reading.range);
        assertNull(project("status","showCount",false).reading);
    }

    @Test void markRoleAndUntimedOrPaused() {
        StatusBoard.Value mark = project("mark","otherName","A","markRole",MarkRole.SOURCE);
        assertNull(mark.reading);
        assertTrue(mark.caption.contains("To A"));
        StatusBoard.Value paused = project("mark","otherName","B","markRole",MarkRole.TARGET,
                "remaining",99,"total",120,"paused",true);
        assertTrue(paused.caption.contains("Paused"));
        assertTrue(paused.needsLabel);
        assertTrue(paused.compact.contains("From B"));
        assertTrue(paused.caption.contains("From B"));
        assertEquals(99/120.0,LabelFormat.fraction(paused.reading),1e-9);
    }
}

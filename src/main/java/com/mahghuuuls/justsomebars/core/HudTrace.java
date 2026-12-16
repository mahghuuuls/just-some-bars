package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;

import java.util.Map;

/** Observations for one editor frame. No supplier, world, exception or retained player reference. */
public final class HudTrace {
    public enum Rule {
        UNKNOWN, AVAILABLE, HIDE_FULL, HIDE_ZERO, ALWAYS, ABSORPTION
    }

    public enum Reason {
        UNKNOWN, DRAWN, FULL, HIDDEN, ORIGINAL, LOCKED, ABSENT, PENDING, NOT_REGISTERED,
        READ_FAILED, MEASURE_FAILED, DRAW_FAILED, FOOD_CLAIM, ZERO, NO_ANCHOR,
        MOD_MISSING, UNVERIFIED, CANCELED, NO_FRAME, UNAVAILABLE, NOT_GRANTED, SAMPLE
    }

    public static final class Row {
        public final String id;
        public final String source;
        public final boolean registered;
        public final Reading value;
        public final Display owner;
        public Display requested;
        public final Rule rule;
        public Reason reason;
        public boolean reserved;
        public boolean fallbackFill, fallbackFrame;

        private Row(String id, String source, Reading value, Display owner, Rule rule, Reason reason) {
            this.id = id;
            this.source = source;
            this.value = value;
            this.owner = owner;
            requested = owner;
            this.rule = rule;
            this.reason = reason;
            registered = reason != Reason.NOT_REGISTERED && reason != Reason.MOD_MISSING;
        }

        public String amount() {
            if (value.state != Reading.State.AVAILABLE) return value.state == Reading.State.PENDING ? "Pending" : "Unavailable";
            String current = number(value.value);
            if (value.range == Reading.Range.MAXIMUM) return current + " / " + number(value.high);
            if (value.range == Reading.Range.DISPLAY) return current + " (scale " + number(value.low) + " to " + number(value.high) + ")";
            return current;
        }

        private static String number(double n) {
            return n == (long) n ? Long.toString((long) n) : Double.toString(n);
        }
    }

    public final Map<String, Row> rows = new java.util.TreeMap<>();

    public void record(String id, String source, Reading reading, Display owner, Rule rule, Reason reason) {
        rows.put(id, new Row(id, source, reading, owner, rule, reason));
    }

    public void includeVanilla() {
        for (String name : new String[]{"health", "absorption", "hunger", "mount_health", "air", "armor", "toughness"}) {
            String id = "justsomebars:" + name;
            if (!rows.containsKey(id)) record(id, "minecraft", Reading.ABSENT, null, Rule.UNKNOWN, Reason.NO_FRAME);
        }
    }

    public boolean hasSamples() {
        for (Row row : rows.values()) if (row.reason == Reason.SAMPLE) return true;
        return false;
    }

    public void missing(String id) {
        if (!rows.containsKey(id)) record(id, id.split(":", 2)[0], Reading.ABSENT, null, Rule.UNKNOWN, Reason.NOT_REGISTERED);
    }

    public void provider(String source, ProviderRow row, FeedbackPolicy policy, Display handoff, boolean pending) {
        Reading value = row.reading;
        Reason reason = value.state == Reading.State.PENDING ? Reason.PENDING
                : value.state == Reading.State.ABSENT ? Reason.ABSENT
                : pending ? Reason.LOCKED : policy.owner == Display.HIDDEN ? Reason.HIDDEN
                : policy.owner == Display.ORIGINAL ? Reason.ORIGINAL
                : row.opacity <= 0 && policy.hideFull ? Reason.FULL : Reason.UNKNOWN;
        record(row.entry.id, source, value, handoff, policy.hideFull ? Rule.HIDE_FULL : Rule.AVAILABLE, reason);
        rows.get(row.entry.id).requested = policy.owner;
    }

    public void result(String id, Reason reason) {
        Row row = rows.get(id);
        if (row != null) row.reason = reason;
    }

    private final java.util.Set<String> draws = new java.util.HashSet<>();

    public void drawn(String id) { draws.add(id); }

    public void finish(HudGroups.Frame frame) {
        for (String id : draws) {
            Row row = rows.get(id);
            if (row != null && row.reason != Reason.SAMPLE) row.reason = Reason.DRAWN;
        }
        for (Row row : rows.values()) row.reserved = frame != null && frame.box(row.id) != null;
    }
}

package com.mahghuuuls.justsomebars.core;

import java.util.Locale;

/** Stable per-definition settings key. Everything after the kind is the provider's exact identifier. */
public final class StatusKey {
    public enum Kind {
        POOL(0x45bcd7), STATUS(0x75c783), COOLDOWN(0xeab45a), MARK(0xc692ed);
        public final int color;
        Kind(int color) { this.color = color; }
        public String wire() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final String PREFIX = "justsomebars:sw/";
    public final Kind kind;
    public final String id;
    public final String key;

    private StatusKey(Kind kind, String id) {
        this.kind = kind;
        this.id = id;
        key = PREFIX + kind.wire() + "/" + id;
    }

    public static StatusKey of(Kind kind, String id) {
        if (kind == null || id == null || id.isEmpty()) return null;
        for (int i = 0; i < id.length(); ++i) {
            char c = id.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c) || c == '\u00a7') return null;
        }
        return new StatusKey(kind, id);
    }

    public static StatusKey parse(String key) {
        if (!key.startsWith(PREFIX)) return null;
        int end = key.indexOf('/', PREFIX.length());
        if (end < 0) return null;
        String kind = key.substring(PREFIX.length(), end);
        for (Kind k : Kind.values()) if (k.wire().equals(kind)) return of(k, key.substring(end + 1));
        return null;
    }

    public boolean matches(String name, String query) {
        String text = (kind.wire() + " " + id + " " + name).toLowerCase(Locale.ROOT);
        for (String word : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!text.contains(word)) return false;
        }
        return true;
    }
}

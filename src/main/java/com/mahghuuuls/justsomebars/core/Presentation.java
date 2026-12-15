package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Resolved display choices for a HUD or preview. No gameplay state or persisted values. */
public final class Presentation {
    public enum Content { CURRENT, CURRENT_MAX, MISSING, PERCENT }
    public enum Format { AUTOMATIC, EXACT, COMPACT }
    public enum Dimension {
        WIDTH(80, 9), HEIGHT(12, 9), ICON(9, 1), TEXT_PERCENT(100, 1), GAP(1, 0);

        final int initial;
        public final int minimum;

        public String key() { return this == ICON ? "icon_size" : name().toLowerCase(java.util.Locale.ROOT); }

        public boolean accepts(int value) { return value >= minimum && value <= 32767; }

        Dimension(int initial, int minimum) {
            this.initial = initial;
            this.minimum = minimum;
        }
    }

    public static final class Spec {
        public final Mode mode;
        public final Content content;
        public final Format format;
        public final boolean icon, textAbove;
        public final int width, height, iconSize, gap, textPercent;

        private Spec(Choice choice, EnumMap<Dimension, Integer> defaults) {
            mode = choice.mode;
            content = choice.content;
            format = choice.format;
            icon = choice.icon;
            textAbove = choice.textAbove;
            width = choice.sizes.getOrDefault(Dimension.WIDTH, defaults.get(Dimension.WIDTH));
            height = choice.sizes.getOrDefault(Dimension.HEIGHT, defaults.get(Dimension.HEIGHT));
            iconSize = choice.sizes.getOrDefault(Dimension.ICON, defaults.get(Dimension.ICON));
            textPercent = choice.sizes.getOrDefault(Dimension.TEXT_PERCENT, defaults.get(Dimension.TEXT_PERCENT));
            gap = choice.sizes.getOrDefault(Dimension.GAP, defaults.get(Dimension.GAP));
        }

        public int dimension(Dimension key) {
            switch (key) {
                case WIDTH: return width;
                case HEIGHT: return height;
                case ICON: return iconSize;
                case TEXT_PERCENT: return textPercent;
                case GAP: return gap;
                default: throw new AssertionError(key);
            }
        }

        public int step() { return height + gap; }

        public float textScale(int guiScale) {
            // At 1x shrinking the default bitmap loses entire strokes.
            return (guiScale == 1 ? 1F : 0.75F) * textPercent / 100F;
        }
    }

    private static final class Choice {
        Mode mode;
        Content content = Content.CURRENT;
        Format format = Format.AUTOMATIC;
        boolean icon = true;
        boolean textAbove;
        final EnumMap<Dimension, Integer> sizes = new EnumMap<>(Dimension.class);
    }

    private final Map<String, Choice> choices = new HashMap<>();
    private final EnumMap<Dimension, Integer> defaults = new EnumMap<>(Dimension.class);
    private final Map<String, Spec> resolved = new HashMap<>();
    private final Choice inherited = new Choice();
    private Spec base;

    public Presentation() { reset(); }

    void reset() {
        choices.clear();
        resolved.clear();
        for (Dimension d : Dimension.values()) defaults.put(d, d.initial);
        base = new Spec(inherited, defaults);
    }

    public Spec get(String id) {
        return resolved.getOrDefault(id, base);
    }

    /** Null mode inherits the entry recommendation. Icon visibility is independent. */
    public void select(String id, Mode mode, Content content, Format format, boolean icon) {
        select(id, mode, content, format, icon, false);
    }

    public void select(String id, Mode mode, Content content, Format format, boolean icon, boolean textAbove) {
        Objects.requireNonNull(content);
        Objects.requireNonNull(format);
        Choice choice = choices.computeIfAbsent(id, key -> new Choice());
        choice.mode = mode;
        choice.content = content;
        choice.format = format;
        choice.icon = icon;
        choice.textAbove = textAbove;
        resolved.put(id, new Spec(choice, defaults));
    }

    public void global(Dimension dimension, int value) {
        validate(dimension, value);
        defaults.put(dimension, value);
        base = new Spec(inherited, defaults);
        choices.forEach((id, choice) -> resolved.put(id, new Spec(choice, defaults)));
    }

    /** Null removes just this field's override. */
    public void override(String id, Dimension dimension, Integer value) {
        if (value != null) validate(dimension, value);
        Choice choice = choices.computeIfAbsent(id, key -> new Choice());
        if (value == null) choice.sizes.remove(dimension);
        else choice.sizes.put(dimension, value);
        resolved.put(id, new Spec(choice, defaults));
    }

    private static void validate(Dimension dimension, int value) {
        if (!dimension.accepts(value)) throw new IllegalArgumentException(dimension.name());
    }
}

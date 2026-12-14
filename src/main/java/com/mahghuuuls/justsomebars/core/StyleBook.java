package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Registration.Result;
import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Configured IDs survive both missing providers and texture reloads. */
public final class StyleBook {
    public static final String CLASSIC = "justsomebars:classic";
    public static final String BORDERLESS = "justsomebars:borderless";
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final EnumMap<Kind, Group> groups = new EnumMap<>(Kind.class);
    private final Map<String, BarColors> colors = new HashMap<>();

    private static final class Group {
        final Map<String, Style> styles = new TreeMap<>();
        final Map<String, String> sources = new HashMap<>();
        final Map<String, String> overrides = new HashMap<>();
        String global = CLASSIC;
    }

    public StyleBook() {
        for (Kind kind : Kind.values()) groups.put(kind, new Group());
        for (String name : new String[]{"classic", "flat", "smooth", "glossy", "striped"}) builtIn(Kind.FILL, name);
        for (String name : new String[]{"classic", "minimal", "rpg", "borderless"}) builtIn(Kind.FRAME, name);
    }

    void resetPreferences() {
        colors.clear();
        for (Group group : groups.values()) {
            group.global = CLASSIC;
            group.overrides.clear();
        }
    }

    private void builtIn(Kind kind, String name) {
        String id = "justsomebars:" + name;
        String dir = kind == Kind.FILL ? "fills/" : "frames/";
        String label = name.equals("rpg") ? "RPG" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
        groups.get(kind).styles.put(id, new Style(kind, id, label, id.equals(BORDERLESS) ? null
                : "justsomebars:textures/gui/hud/" + dir + name + ".png"));
    }

    public static boolean validId(String id) {
        return id != null && ID.matcher(id).matches() && !id.contains("..") && !id.contains(":/");
    }

    Result register(String source, Style style, Consumer<String> report) {
        if (source == null || source.trim().isEmpty() || style == null || style.kind == null
                || !validId(style.id) || style.id.startsWith("justsomebars:") || style.label == null
                || style.label.trim().isEmpty() || !validId(style.texture) || !style.texture.endsWith(".png")) {
            report.accept("Invalid HUD style from " + source);
            return Result.INVALID;
        }
        Group group = groups.get(style.kind);
        if (group.styles.putIfAbsent(style.id, style) != null) {
            report.accept("Duplicate style " + style.id + " from " + source + ", held by " + group.sources.get(style.id));
            return Result.DUPLICATE;
        }
        group.sources.put(style.id, source);
        return Result.ACCEPTED;
    }

    public Collection<Style> available(Kind kind) {
        return Collections.unmodifiableCollection(groups.get(kind).styles.values());
    }

    public Style find(Kind kind, String id) { return groups.get(kind).styles.get(id); }

    public void global(Kind kind, String id) { groups.get(kind).global = Objects.requireNonNull(id); }

    public void select(Kind kind, String entry, String id) {
        Map<String, String> overrides = groups.get(kind).overrides;
        if (id == null) overrides.remove(entry);
        else overrides.put(entry, id);
    }

    public String selected(Kind kind, String entry) {
        Group group = groups.get(kind);
        return group.overrides.getOrDefault(entry, group.global);
    }

    public void colors(String entry, BarColors choice) {
        if (choice == null) colors.remove(entry);
        else colors.put(entry, choice);
    }

    public BarColors colors(String entry) { return colors.getOrDefault(entry, BarColors.DEFAULT); }
}

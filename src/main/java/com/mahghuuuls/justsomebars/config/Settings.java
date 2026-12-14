package com.mahghuuuls.justsomebars.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.core.BarColors;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import com.mahghuuuls.justsomebars.core.StyleBook;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static com.mahghuuuls.justsomebars.core.Presentation.Dimension;

/** Validated source layers stay separate. A player change never captures an unrelated inherited field. */
public final class Settings {
    public enum Origin { BUILT_IN, PACK, LOCKED, PLAYER }

    private final JsonObject pack, personal, defaults;
    private final Set<String> groups;

    Settings(JsonObject pack, JsonObject player, Consumer<String> packError, Consumer<String> playerError) {
        this.pack = pack;
        personal = player;
        defaults = locked() ? object(object(player, "lock"), "defaults") : pack;
        groups = names("groups");
        groups.add("left");
        groups.add("right");
        if (locked()) {
            Set<String> live = new HashSet<>();
            live.add("left");
            live.add("right");
            for (JsonObject source : new JsonObject[]{pack, personal}) {
                for (Map.Entry<String, JsonElement> e : object(source, "groups").entrySet()) live.add(e.getKey());
            }
            checkGroups(pack, "pack.json", live, packError);
            checkGroups(defaults, "player.json.lock.defaults", groups, playerError);
        } else checkGroups(pack, "pack.json", groups, packError);
        checkGroups(personal, "player.json", groups, playerError);
    }

    private boolean applies(String key, JsonElement value) {
        return !key.equals("group") || groups.contains(value.getAsString());
    }

    private static void checkGroups(JsonObject source, String file, Set<String> defined, Consumer<String> report) {
        for (Map.Entry<String, JsonElement> e : object(source, "entries").entrySet()) {
            JsonObject fields = e.getValue().getAsJsonObject();
            if (fields.has("group") && !defined.contains(fields.get("group").getAsString())) {
                report.accept(file + ".entries." + e.getKey() + ".group unknown. Using inherited or suggested group.");
            }
        }
    }

    private boolean defined(JsonObject layer, String section, String name, String key) {
        JsonObject values = fields(layer, section, name);
        return values.has(key) && (!section.equals("entries") || applies(key, values.get(key)));
    }

    public boolean locked() { return personal.has("lock"); }

    public void lock(JsonObject draft, Iterable<String> existing) {
        JsonObject snapshot = new JsonObject();
        snapshot.add("defaults", HudFiles.copy(pack));
        JsonObject known = new JsonObject();
        for (String id : existing) known.addProperty(id, true);
        snapshot.add("known", known);
        draft.add("lock", snapshot);
    }

    public Origin origin(String section, String name, String key) {
        if (defined(personal, section, name, key)) return Origin.PLAYER;
        if (!defined(defaults, section, name, key)) return Origin.BUILT_IN;
        return locked() ? Origin.LOCKED : Origin.PACK;
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : new JsonObject();
    }

    private static JsonObject fields(JsonObject root, String section, String name) {
        return name == null ? object(root, section) : object(object(root, section), name);
    }

    private JsonObject merged(String section, String name) {
        JsonObject result = new JsonObject();
        for (JsonObject layer : new JsonObject[]{defaults, personal}) {
            for (Map.Entry<String, JsonElement> field : fields(layer, section, name).entrySet()) {
                if (!section.equals("entries") || applies(field.getKey(), field.getValue())) {
                    result.add(field.getKey(), field.getValue());
                }
            }
        }
        return result;
    }

    private Set<String> names(String section) {
        Set<String> keys = new HashSet<>();
        for (JsonObject source : new JsonObject[]{defaults, personal}) {
            for (Map.Entry<String, JsonElement> pair : object(source, section).entrySet()) keys.add(pair.getKey());
        }
        return keys;
    }

    private static String text(JsonObject fields, String key, String fallback) {
        return fields.has(key) ? fields.get(key).getAsString() : fallback;
    }

    private static <E extends Enum<E>> E choice(JsonObject fields, String key, Class<E> type, E fallback) {
        return fields.has(key) ? Enum.valueOf(type, fields.get(key).getAsString()) : fallback;
    }

    private static int color(JsonObject fields, String key, int fallback) {
        if (!fields.has(key)) return fallback;
        String hex = fields.get(key).getAsString().substring(1);
        return (int) Long.parseLong(hex.length() == 6 ? "ff" + hex : hex, 16);
    }

    public void apply(SurvivalLayout layout) {
        layout.resetPreferences();
        JsonObject global = merged("global", null);
        dimensions(layout.presentation, global, null);
        layout.spacing(choice(global, "spacing", SurvivalLayout.Spacing.class, SurvivalLayout.Spacing.AUTOMATIC));
        layout.bonus = choice(global, "absorption", HealthFrame.Bonus.class, HealthFrame.Bonus.BESIDE);
        if (locked()) {
            Set<String> known = new HashSet<>();
            for (Map.Entry<String, JsonElement> field : object(object(personal, "lock"), "known").entrySet()) {
                if (field.getValue().getAsBoolean()) known.add(field.getKey());
            }
            layout.lock(known);
        }
        for (Kind kind : Kind.values()) {
            String key = kind.name().toLowerCase(Locale.ROOT);
            if (global.has(key)) layout.styles.global(kind, global.get(key).getAsString());
        }
        for (String name : groups) {
            JsonObject f = merged("groups", name);
            HudGroups.Anchor anchor = choice(f, "anchor", HudGroups.Anchor.class, name.equals("right")
                    ? HudGroups.Anchor.HOTBAR_RIGHT : HudGroups.Anchor.HOTBAR_LEFT);
            HudGroups.Growth growth = choice(f, "growth", HudGroups.Growth.class,
                    anchor.name().startsWith("TOP_") ? HudGroups.Growth.DOWN : HudGroups.Growth.UP);
            layout.groups.group(name, anchor, growth, integer(f, "x", 0), integer(f, "y", 0));
        }
        for (String id : names("entries")) {
            JsonObject f = merged("entries", id);
            String group = text(f, "group", null);
            layout.groups.assign(id, group, integer(f, "order", null));
            if (f.has("owner")) layout.setOwner(id, Display.valueOf(f.get("owner").getAsString()));
            if (f.has("hideFull")) layout.hideFull(id, f.get("hideFull").getAsBoolean());
            if (f.has("spacing")) layout.spacing(id, SurvivalLayout.Spacing.valueOf(f.get("spacing").getAsString()));
            layout.presentation.select(id, choice(f, "mode", Entry.Mode.class, null),
                    choice(f, "content", Presentation.Content.class, Presentation.Content.CURRENT),
                    choice(f, "format", Presentation.Format.class, Presentation.Format.AUTOMATIC),
                    !f.has("icon") || f.get("icon").getAsBoolean());
            dimensions(layout.presentation, f, id);
            layout.styles.select(Kind.FILL, id, text(f, "fill", null));
            layout.styles.select(Kind.FRAME, id, text(f, "frame", null));
            layout.styles.colors(id, new BarColors(f.has("color") ? BarColors.Ramp.solid(color(f, "color", 0)) : null,
                    f.has("background") ? color(f, "background", 0) : null,
                    color(f, "border", -1), color(f, "text", -1)));
        }
        layout.hunger(layout.owner(SurvivalLayout.HUNGER, Display.BARS));
        layout.air(layout.owner(SurvivalLayout.AIR, Display.BARS));
    }

    private static Integer integer(JsonObject f, String key, Integer fallback) {
        return f.has(key) ? Integer.valueOf(f.get(key).getAsInt()) : fallback;
    }

    private static void dimensions(Presentation p, JsonObject fields, String id) {
        for (Dimension d : Dimension.values()) {
            String key = d.key();
            if (!fields.has(key)) continue;
            int n = fields.get(key).getAsInt();
            if (id == null) p.global(d, n);
            else p.override(id, d, n);
        }
    }

    /** Remove invalid fields only from the in-memory working document. Unknown members survive. */
    static void validate(JsonObject root, String file, boolean player, Consumer<String> report) {
        for (String section : new String[]{"global", "groups", "entries"}) {
            if (!root.has(section)) continue;
            String path = file + "." + section;
            if (!root.get(section).isJsonObject()) {
                reject(root, section, path, report);
                continue;
            }
            JsonObject block = object(root, section);
            if (section.equals("global")) validateFields(block, section, path, report);
            else for (Map.Entry<String, JsonElement> entry : new ArrayList<>(block.entrySet())) {
                String name = entry.getKey();
                if (!entry.getValue().isJsonObject()) reject(block, name, path + "." + name, report);
                else validateFields(entry.getValue().getAsJsonObject(), section, path + "." + name, report);
            }
        }
        if (player && root.has("lock")) {
            JsonObject lock = object(root, "lock");
            JsonObject frozen = object(lock, "defaults");
            if (!lock.has("known") || !lock.get("known").isJsonObject() || !frozen.has("schema")
                    || !"1".equals(frozen.get("schema").toString())) {
                reject(root, "lock", file + ".lock", report);
                return;
            }
            JsonObject known = object(lock, "known");
            for (Map.Entry<String, JsonElement> e : new ArrayList<>(known.entrySet())) {
                if (!e.getValue().isJsonPrimitive() || !e.getValue().getAsJsonPrimitive().isBoolean()) {
                    reject(known, e.getKey(), file + ".lock.known." + e.getKey(), report);
                }
            }
            validate(frozen, file + ".lock.defaults", false, report);
        }
    }

    private static void reject(JsonObject fields, String key, String path, Consumer<String> report) {
        fields.remove(key);
        report.accept(path + " invalid. Using inherited or built-in value.");
    }

    private static void validateFields(JsonObject f, String section, String path, Consumer<String> report) {
        for (Map.Entry<String, JsonElement> e : new ArrayList<>(f.entrySet())) {
            try {
                if (valid(section, e.getKey(), e.getValue())) continue;
            } catch (IllegalArgumentException | ArithmeticException | UnsupportedOperationException | IllegalStateException ignored) {
                // Wrong primitive type, enum or numeric range.
            }
            reject(f, e.getKey(), path + "." + e.getKey(), report);
        }
    }

    private static String string(JsonElement value) {
        if (!value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
        return value.getAsString();
    }

    private static boolean valid(String section, String key, JsonElement v) {
        if (section.equals("groups")) {
            switch (key) {
                case "anchor": return HudGroups.Anchor.valueOf(string(v)) != null;
                case "growth": return HudGroups.Growth.valueOf(string(v)) != null;
                case "x": case "y": return Math.abs((long) number(v)) <= 32767;
                default: return true;
            }
        }
        for (Dimension d : Dimension.values()) {
            if (d.key().equals(key)) return d.accepts(number(v));
        }
        switch (key) {
            case "fill": case "frame": return StyleBook.validId(string(v));
            case "spacing": return SurvivalLayout.Spacing.valueOf(string(v)) != null;
            default: break;
        }
        if (section.equals("global")) return !key.equals("absorption") || HealthFrame.Bonus.valueOf(string(v)) != null;
        switch (key) {
            case "color": case "background": case "border": case "text":
                return string(v).matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?");
            case "order": number(v); return true;
            case "group": return v.getAsJsonPrimitive().isString() && !string(v).trim().isEmpty();
            case "hideFull": case "icon": return v.getAsJsonPrimitive().isBoolean();
            case "mode": return Entry.Mode.valueOf(string(v)) != null;
            case "owner": return Display.valueOf(string(v)) != null;
            case "content": return Presentation.Content.valueOf(string(v)) != null;
            case "format": return Presentation.Format.valueOf(string(v)) != null;
            default: return true;
        }
    }

    private static int number(JsonElement value) {
        if (!value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
        return value.getAsBigDecimal().intValueExact();
    }
}

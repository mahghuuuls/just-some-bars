package com.mahghuuuls.justsomebars.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Only portable settings participate in reset and export. Unknown fields stay in their source. */
final class Preferences {
    private static final Set<String> GROUP = keys("anchor growth x y defaultX");
    private static final Set<String> SIZE = keys("width height icon_size text_percent gap spacing");
    private static final Set<String> STYLE = keys("fill frame");
    private static final Set<String> EFFECTS = keys("stepped flash pulse fade trail marker tint stops trailStyle"
            + " holdMs durationMs intensity trailOpacity trailColor color background border text");
    private static final Set<String> DISPLAY = keys("always order group hideFull icon mode owner content format selected textAbove");

    private static Set<String> keys(String list) {
        return new HashSet<>(Arrays.asList(list.split(" ")));
    }

    private Preferences() {}

    static boolean xp(String key) {
        return key.equals("xp_position") || key.equals("xp_text_percent") || key.equals("xp_offset_y");
    }

    static boolean includes(String section, String key, boolean appearance) {
        if (section.equals("groups")) return !appearance && GROUP.contains(key);
        if (STYLE.contains(key) || !appearance && SIZE.contains(key)) return true;
        if (section.equals("global")) return key.equals("feedback") || !appearance && (key.equals("absorption") || xp(key));
        return EFFECTS.contains(key) || !appearance && DISPLAY.contains(key);
    }

    static JsonObject ensure(JsonObject root, String section, String name) {
        if (!root.has(section)) root.add(section, new JsonObject());
        JsonObject block = root.getAsJsonObject(section);
        if (name == null) return block;
        if (!block.has(name)) block.add(name, new JsonObject());
        return block.getAsJsonObject(name);
    }

    static void validateMasks(JsonObject player, java.util.function.Consumer<String> report) {
        JsonObject masks = block(player, "builtins", "player.json", report);
        if (masks == null) return;
        for (String section : Arrays.asList("global", "entries", "groups")) {
            JsonObject group = block(masks, section, "player.json.builtins", report);
            if (group == null) continue;
            String path = "player.json.builtins." + section;
            if (section.equals("global")) validateKeys(group, section, path, report);
            else for (String name : names(group)) {
                JsonObject row = block(group, name, path, report);
                if (row != null) validateKeys(row, section, path + "." + name, report);
            }
        }
    }

    private static Set<String> names(JsonObject group) {
        Set<String> names = new HashSet<>();
        group.entrySet().forEach(e -> names.add(e.getKey()));
        return names;
    }

    private static JsonObject block(JsonObject parent, String key, String path,
                                    java.util.function.Consumer<String> report) {
        if (!parent.has(key)) return null;
        if (parent.get(key).isJsonObject()) return parent.getAsJsonObject(key);
        Settings.reject(parent, key, path + "." + key, report);
        return null;
    }

    private static void validateKeys(JsonObject row, String section, String path,
                                     java.util.function.Consumer<String> report) {
        for (String key : names(row)) {
            JsonElement value = row.get(key);
            if (includes(section, key, false) && !(value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean())) {
                Settings.reject(row, key, path + "." + key, report);
            }
        }
    }
}

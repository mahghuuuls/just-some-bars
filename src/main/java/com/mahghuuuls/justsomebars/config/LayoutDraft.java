package com.mahghuuuls.justsomebars.config;

import com.google.gson.JsonObject;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.Presentation.Dimension;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/** History contains only personal preferences. Samples and pointer state never enter the document. */
public final class LayoutDraft {
    private final HudFiles files;
    private final Deque<JsonObject> past = new ArrayDeque<>(), future = new ArrayDeque<>();
    private JsonObject current;
    private Settings resolved;
    private String nudging;

    public void finishNudge() { nudging = null; }

    public void nudge(String group, int dx, int dy) {
        HudGroups.Group old = preview.groups.get(group);
        int x = Math.max(-32767, Math.min(32767, old.x + dx));
        int y = Math.max(-32767, Math.min(32767, old.y + dy));
        if (x == old.x && y == old.y) return;
        boolean continuing = group.equals(nudging);
        JsonObject next = HudFiles.copy(continuing ? past.peek() : current);
        HudGroups.Group start = continuing ? nudgeStart : old;
        if (start.x != x || start.y != y) {
            JsonObject fields = section(section(next, "groups"), group);
            writeHorizontal(fields, start, x);
            if (start.y != y) fields.addProperty("y", y);
        }
        if (!continuing) {
            remember(current);
            nudgeStart = old;
        }
        restore(next);
        nudging = group;
        if (current.equals(past.peek())) {
            past.pop();
            finishNudge();
        }
    }

    private HudGroups.Group nudgeStart;
    public final SurvivalLayout preview = new SurvivalLayout();

    public LayoutDraft(HudFiles files) {
        this.files = files;
        current = files.draft();
        restore(current);
    }

    private void restore(JsonObject value) {
        resolved = files.preview(value);
        resolved.apply(preview);
        current = value;
    }

    private boolean change(Consumer<JsonObject> action) {
        finishNudge();
        JsonObject next = HudFiles.copy(current);
        action.accept(next);
        if (current.equals(next)) return false;
        JsonObject previous = current;
        restore(next);
        remember(previous);
        return true;
    }

    private void remember(JsonObject previous) {
        past.push(previous);
        if (past.size() > 100) past.removeLast();
        future.clear();
    }

    public boolean canUndo() { return !past.isEmpty(); }
    public boolean canRedo() { return !future.isEmpty(); }

    public void undo() {
        finishNudge();
        if (!canUndo()) return;
        future.push(current);
        restore(past.pop());
    }

    public void redo() {
        finishNudge();
        if (!canRedo()) return;
        past.push(current);
        restore(future.pop());
    }

    private static JsonObject section(JsonObject parent, String name) {
        if (!parent.has(name)) parent.add(name, new JsonObject());
        return parent.getAsJsonObject(name);
    }

    private static JsonObject entry(JsonObject doc, String id) {
        return section(section(doc, "entries"), id);
    }

    private static void writeHorizontal(JsonObject fields, HudGroups.Group start, int x) {
        if (start.x != x) fields.addProperty("x", x);
        else if (HudGroups.builtIn(start)) fields.addProperty("defaultX", true);
    }

    public void move(String group, HudGroups.Anchor anchor, HudGroups.Growth growth, int x, int y) {
        HudGroups.Group old = preview.groups.get(group);
        if (old.anchor == anchor && old.growth == growth && old.x == x && old.y == y) return;
        change(doc -> {
            JsonObject g = section(section(doc, "groups"), group);
            if (old.anchor != anchor) g.addProperty("anchor", anchor.name());
            if (old.growth != growth || old.anchor != anchor) g.addProperty("growth", growth.name());
            writeHorizontal(g, old, x);
            if (old.y != y) g.addProperty("y", y);
        });
    }

    public void assign(String id, String group) {
        change(doc -> entry(doc, id).addProperty("group", group));
    }

    public void reorder(List<String> ids) {
        change(doc -> {
            for (int i = 0; i < ids.size(); i++) entry(doc, ids.get(i)).addProperty("order", i);
        });
    }

    public void editSize(String id, Dimension key, Integer value, boolean edited) {
        if (edited) size(id, key, value);
    }

    void size(String id, Dimension key, Integer value) {
        if (value == null && !personal(id, key.key())) return;
        change(doc -> {
            JsonObject fields = id == null ? section(doc, "global") : entry(doc, id);
            if (value == null) Settings.inherit(doc, id, key.key());
            else fields.addProperty(key.key(), value);
        });
    }

    public String value(String id, String key, String fallback) {
        return resolved.value(id, key, fallback);
    }

    public boolean personal(String id, String key) {
        return resolved.origin(id == null ? "global" : "entries", id, key) == Settings.Origin.PLAYER;
    }

    public void set(String id, String key, String value) {
        if (value == null && !personal(id, key)) return;
        change(doc -> {
            JsonObject fields = id == null ? section(doc, "global") : entry(doc, id);
            if (value == null) Settings.inherit(doc, id, key);
            else if ("true".equals(value) || "false".equals(value)) fields.addProperty(key, Boolean.valueOf(value));
            else if (value.matches("-?[0-9]+")) fields.addProperty(key, Integer.parseInt(value));
            else fields.addProperty(key, value);
        });
    }

    public enum Scope { ENTRY, GROUP, APPEARANCE, EVERYTHING }

    public java.util.Set<String> configured() { return resolved.configured(); }

    public Settings.Origin origin(String id, String key) {
        return resolved.origin(id == null ? "global" : "entries", id, key);
    }

    public boolean locked() { return resolved.locked(); }
    public boolean hasPack() { return resolved.hasPack(); }

    public void toggleLock(Iterable<String> ids) {
        change(doc -> {
            if (locked()) doc.remove("lock");
            else resolved.lock(doc, ids);
        });
    }

    public void enable(String id) {
        if (preview.pending(id)) change(doc -> {
            doc.getAsJsonObject("lock").getAsJsonObject("known").addProperty(id, true);
            entry(doc, id).addProperty("owner", "BARS");
        });
    }

    public boolean reset(Scope scope, String id, String group, java.util.function.Function<String, String> groupOf,
                      boolean usePack) {
        return change(doc -> resolved.reset(doc, scope, id, group, groupOf, usePack && hasPack()));
    }

    public void resetXp(boolean usePack) {
        change(doc -> resolved.resetXp(doc, usePack && hasPack()));
    }

    public String export() throws IOException { return files.export(resolved.portable()); }

    public List<String> validate() {
        List<String> results = new java.util.ArrayList<>();
        files.validateEditor(results::add);
        return results;
    }

    public void apply(SurvivalLayout live) throws IOException {
        files.save(current).apply(live);
    }
}

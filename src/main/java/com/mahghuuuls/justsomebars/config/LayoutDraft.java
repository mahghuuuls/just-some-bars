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
    public final SurvivalLayout preview = new SurvivalLayout();

    public LayoutDraft(HudFiles files) {
        this.files = files;
        current = files.draft();
        restore(current);
    }

    private void restore(JsonObject value) {
        files.preview(value).apply(preview);
        current = value;
    }

    private void change(Consumer<JsonObject> action) {
        JsonObject next = HudFiles.copy(current);
        action.accept(next);
        if (current.equals(next)) return;
        JsonObject previous = current;
        restore(next);
        past.push(previous);
        if (past.size() > 100) past.removeLast();
        future.clear();
    }

    public boolean canUndo() { return !past.isEmpty(); }
    public boolean canRedo() { return !future.isEmpty(); }

    public void undo() {
        if (!canUndo()) return;
        future.push(current);
        restore(past.pop());
    }

    public void redo() {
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

    public void move(String group, HudGroups.Anchor anchor, HudGroups.Growth growth, int x, int y) {
        HudGroups.Group old = preview.groups.get(group);
        if (old.anchor == anchor && old.growth == growth && old.x == x && old.y == y) return;
        change(doc -> {
            JsonObject g = section(section(doc, "groups"), group);
            if (old.anchor != anchor) g.addProperty("anchor", anchor.name());
            if (old.growth != growth || old.anchor != anchor) g.addProperty("growth", growth.name());
            if (old.x != x) g.addProperty("x", x);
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
        if (value == null && (id == null ? !current.has("global")
                : !current.has("entries") || !current.getAsJsonObject("entries").has(id))) return;
        change(doc -> {
            JsonObject fields = id == null ? section(doc, "global") : entry(doc, id);
            if (value == null) fields.remove(key.key());
            else fields.addProperty(key.key(), value);
        });
    }

    public void reset() {
        change(doc -> {
            // Reset geometry across all rows. Keep styles, ownership, lock and unknown fields.
            if (doc.has("global")) clearSizes(doc.getAsJsonObject("global"));
            if (doc.has("entries")) doc.getAsJsonObject("entries").entrySet().forEach(e -> {
                JsonObject fields = e.getValue().getAsJsonObject();
                clearSizes(fields);
                fields.remove("order");
                fields.remove("group");
            });
            if (doc.has("groups")) doc.getAsJsonObject("groups").entrySet().forEach(e -> {
                JsonObject group = e.getValue().getAsJsonObject();
                for (String key : new String[]{"anchor", "growth", "x", "y"}) group.remove(key);
            });
        });
    }

    private static void clearSizes(JsonObject fields) {
        for (Dimension dimension : Dimension.values()) fields.remove(dimension.key());
    }

    public void apply(SurvivalLayout live) throws IOException {
        files.save(current).apply(live);
    }
}

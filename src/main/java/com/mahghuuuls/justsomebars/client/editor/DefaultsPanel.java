package com.mahghuuuls.justsomebars.client.editor;

import com.mahghuuuls.justsomebars.config.LayoutDraft;
import com.mahghuuuls.justsomebars.config.LayoutDraft.Scope;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Modal controls share the editor transaction. Only Save on the parent can install changes. */
final class DefaultsPanel extends Gui {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final LayoutDraft draft;
    private final Set<String> registered;
    private final Map<GuiButton, Runnable> buttons = new LinkedHashMap<>();
    private final Map<GuiButton, String> hints = new LinkedHashMap<>();
    private final Function<String, String> groupOf;
    private boolean pack, confirm;
    private String unchanged;
    private String selected, label;
    private List<String> report;
    private int page, next, left, y;
    boolean open;

    DefaultsPanel(LayoutDraft draft, Set<String> registered, Function<String, String> groupOf) {
        this.draft = draft;
        this.registered = registered;
        this.groupOf = groupOf;
    }

    void show(String id, String name) {
        selected = id;
        label = name;
        open = true;
        unchanged = null;
        pack = draft.hasPack();
        buttons.clear();
    }

    void back() {
        if (report == null && !confirm) open = false;
        report = null;
        confirm = false;
        buttons.clear();
    }

    void click(int x, int y, int button) {
        if (button != 0) return;
        for (Map.Entry<GuiButton, Runnable> e : buttons.entrySet()) {
            if (e.getKey().mousePressed(mc, x, y)) {
                e.getKey().playPressSound(mc.getSoundHandler());
                Runnable action = e.getValue();
                buttons.clear();
                unchanged = null;
                action.run();
                return;
            }
        }
    }

    private void button(int x, int dy, int width, String text, Runnable action) {
        button(x, dy, width, text, action, null);
    }

    private void button(int x, int dy, int width, String text, Runnable action, String hint) {
        GuiButton b = new GuiButton(buttons.size(), left + x, y + dy, width, 20, text);
        buttons.put(b, action);
        if (hint != null) hints.put(b, hint);
    }

    private void line(int dy, String text, int color) {
        String clipped = mc.fontRenderer.getStringWidth(text) <= 296 ? text
                : mc.fontRenderer.trimStringToWidth(text, 283) + "...";
        drawCenteredString(mc.fontRenderer, clipped, left + 154, y + dy, color);
    }

    private void reset(Scope scope) {
        boolean changed = draft.reset(scope, selected, groupOf.apply(selected), groupOf, pack);
        if (!changed) {
            String target = scope == Scope.ENTRY ? "Entry" : scope == Scope.GROUP ? "Group"
                    : scope == Scope.APPEARANCE ? "Appearance" : "HUD";
            unchanged = target + " already at defaults";
        }
        confirm = false;
        open = !changed;
    }

    private void export() {
        page = 0;
        try {
            report = Collections.singletonList("Draft exported to\n"
                    + "config/justsomebars/exports/\n" + draft.export() + "\n\nInstall in your pack as\nconfig/justsomebars/pack.json\n\nYour settings are unchanged.");
        } catch (IOException | SecurityException | IllegalArgumentException ex) {
            report = Collections.singletonList("Export failed. Check config/justsomebars/exports and disk space.");
        }
    }

    private void validate() {
        page = 0;
        report = draft.validate();
    }

    private void results() {
        List<String> lines = new ArrayList<>();
        for (String message : report) {
            lines.addAll(mc.fontRenderer.listFormattedStringToWidth(message, 290));
            lines.add("");
        }
        int pages = Math.max(1, (lines.size() + 8) / 9);
        page = Math.min(page, pages - 1);
        line(6, pages == 1 ? "Configuration" : "Configuration   " + (page + 1) + " / " + pages, 0xffff55);
        for (int i = 0; i < 9 && page * 9 + i < lines.size(); i++) {
            drawString(mc.fontRenderer, lines.get(page * 9 + i), left + 8, y + 23 + i * 11, 0xffffff);
        }
        if (page > 0) button(0, 130, 98, "Previous", () -> page--);
        if (page + 1 < pages) button(210, 130, 98, "Next", () -> page++);
        button(102, 130, 104, "Back", this::back);
    }

    private void menu(String source) {
        line(3, "Entry: " + label + "    /    Group: " + groupOf.apply(selected), 0xffff55);
        if (draft.hasPack()) {
            button(0, 17, 308, "Reset source > " + source + (pack ? " (recommended)" : ""), () -> pack = !pack,
                    "Choose the source for resets only.");
        } else line(23, "Source: Just Some Bars (no pack defaults)", 0xffffff);
        button(0, 39, 152, "Reset Entry", () -> reset(Scope.ENTRY), "Restore this row only: " + selected);
        button(156, 39, 152, "Reset Group", () -> reset(Scope.GROUP),
                "Restore group position and its rows: " + groupOf.apply(selected));
        button(0, 61, 152, "Reset All Appearance", () -> reset(Scope.APPEARANCE),
                "Restore styles and effects. Keep positions.");
        button(156, 61, 152, "Reset Everything...", () -> confirm = true);
        button(0, 84, 152, draft.locked() ? "Unlock pack updates" : "Lock pack updates",
                () -> draft.toggleLock(registered), draft.locked()
                        ? "Apply pack updates and new rows. Keep edits."
                        : "Freeze inherited settings. Hold new rows.");
        button(156, 84, 152, "Validate Configuration", this::validate);
        button(0, 105, 202, "Export as Modpack Defaults", this::export);
        button(206, 105, 102, "Back to editor", this::back);
        List<String> pending = new ArrayList<>();
        for (String id : registered) if (draft.preview.pending(id)) pending.add(id);
        if (pending.isEmpty()) {
            line(130, unchanged != null ? unchanged : draft.locked() ? "Locked. Pack changes wait until you unlock."
                    : "Unlocked. Pack updates keep your edits.", 0x55ffff);
        } else {
            Collections.sort(pending);
            String id = pending.get(next % pending.size());
            button(0, 127, 202, "New > " + mc.fontRenderer.trimStringToWidth(id, 152), () -> next++,
                    "Cycle waiting entries: " + id);
            button(206, 127, 102, "Enable entry", () -> draft.enable(id), "Show this row and keep the lock.");
        }
        line(148, unchanged != null && !pending.isEmpty() ? unchanged + ". Save in editor."
                : "Save HUD edits in the editor. Export writes now.", 0xffffff);
    }

    String hover() {
        for (GuiButton b : hints.keySet()) if (b.isMouseOver()) return hints.get(b);
        return null;
    }

    void draw(int left, int top, int mx, int my, float ticks) {
        this.left = left;
        y = top - 21;
        hints.clear();
        buttons.clear();
        drawRect(left - 4, y - 1, left + 312, y + 157, 0xef151515);
        String source = pack ? "Modpack defaults" : "Just Some Bars defaults";
        if (report != null) results();
        else if (confirm) {
            line(12, "Reset Everything?", 0xffff55);
            line(35, source, 0xffffff);
            line(53, "Replace all HUD positions, styles and display choices.", 0xffffff);
            line(68, "Your pack lock stays as it is.", 0xffffff);
            line(91, "You can Undo before saving.", 0x55ffff);
            button(0, 118, 152, "Cancel", this::back);
            button(156, 118, 152, "Preview reset", () -> reset(Scope.EVERYTHING));
        } else menu(source);
        for (GuiButton b : buttons.keySet()) b.drawButton(mc, mx, my, ticks);
    }
}

package com.mahghuuuls.justsomebars.client.editor;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.config.DiagnosticReport;
import com.mahghuuuls.justsomebars.config.LayoutDraft;
import com.mahghuuuls.justsomebars.core.HudTrace;
import com.mahghuuuls.justsomebars.core.HudTrace.Reason;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraftforge.fml.common.Loader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class DiagnosticsPanel extends Gui {
    // An opt-in lasts only for this client session. Opening or closing the panel never toggles it.
    private static boolean enabled;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final LayoutDraft draft;
    private final List<String> warnings;
    private final Consumer<String> clipboard;
    private final Consumer<HudTrace> inventory;
    private final Map<String, String> installed = new HashMap<>();
    private final List<GuiButton> controls = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private HudTrace collecting, shown;
    private String selected, feedback;
    private int left, top, page;
    private boolean samples, issues;
    boolean open;

    DiagnosticsPanel(LayoutDraft draft, List<String> warnings, Consumer<String> clipboard, Consumer<HudTrace> inventory) {
        this.draft = draft;
        this.warnings = warnings;
        this.clipboard = clipboard;
        this.inventory = inventory;
    }

    void show(String id) {
        selected = id;
        open = true;
        issues = false;
        feedback = null;
        controls.clear();
        start();
    }

    private void start() {
        collecting = open && enabled ? new HudTrace() : null;
    }

    HudTrace trace() { return collecting; }

    void back() {
        if (issues) issues = false;
        else open = false;
        shown = null;
        controls.clear();
        start();
    }

    private void snapshot(boolean simulated, boolean inWorld) {
        samples = simulated;
        shown = collecting;
        start();
        if (shown == null) return;
        inventory.accept(shown);
        for (String name : new String[]{"health", "absorption", "hunger", "air", "armor", "toughness"}) {
            String id = "justsomebars:" + name;
            if (!shown.rows.containsKey(id)) shown.record(id, "minecraft", Reading.ABSENT, null, HudTrace.Rule.UNKNOWN, Reason.NO_FRAME);
        }
        for (String id : draft.configured()) shown.missing(id);
        shown.finish(inWorld && draft.preview.active() != null ? draft.preview.active().frame : null);
        ids.clear();
        ids.addAll(shown.rows.keySet());
        if (!ids.contains(selected)) selected = ids.get(0);
        for (HudTrace.Row row : shown.rows.values()) {
            row.fallbackFill = fallback(Kind.FILL, row.id);
            row.fallbackFrame = fallback(Kind.FRAME, row.id);
        }
    }

    private boolean fallback(Kind kind, String id) {
        return !draft.preview.styles.selected(kind, id).equals(MeterDrawing.effective(kind, id));
    }

    private void copy() {
        try {
            installed.clear();
            Loader.instance().getIndexedModList().forEach((id, mod) -> {
                if (id.equals("justsomebars") || id.equals("jafs")
                        || shown.rows.values().stream().anyMatch(row -> id.equals(row.source))) {
                    installed.put(id, mod.getVersion());
                }
            });
            DiagnosticReport.copy(shown, draft, installed, warnings, samples, clipboard);
            feedback = "Copied locally. Nothing sent.";
        } catch (RuntimeException failure) {
            feedback = "Clipboard unavailable. Try again.";
        }
    }

    void click(int x, int y, int button) {
        if (button != 0) return;
        for (GuiButton b : controls) {
            if (!b.mousePressed(mc, x, y)) continue;
            b.playPressSound(mc.getSoundHandler());
            feedback = null;
            switch (b.id) {
                case 0: enabled = !enabled; start(); break;
                case 1: back(); break;
                case 2: issues = true; page = 0; break;
                case 3: case 4:
                    int delta = b.id == 3 ? -1 : 1;
                    if (issues) page += delta;
                    else selected = ids.get(Math.floorMod(ids.indexOf(selected) + delta, ids.size()));
                    break;
                case 5: copy(); break;
                default: break;
            }
            controls.clear();
            return;
        }
    }

    private void button(int id, int x, int y, int width, String title) {
        controls.add(new GuiButton(id, left + x, top + y, width, 20, title));
    }

    private void line(int y, String text, int color) {
        String shown = mc.fontRenderer.getStringWidth(text) <= 300 ? text
                : mc.fontRenderer.trimStringToWidth(text, 284) + "...";
        drawCenteredString(mc.fontRenderer, shown, left + 154, top + y, color);
    }

    private void warnings() {
        List<String> lines = new ArrayList<>();
        for (String warning : warnings) {
            lines.addAll(mc.fontRenderer.listFormattedStringToWidth(warning, 290));
            lines.add("");
        }
        int pages = Math.max(1, (lines.size() + 8) / 9);
        page = Math.max(0, Math.min(page, pages - 1));
        line(6, pages == 1 ? "Configuration warnings" : "Configuration warnings   " + (page + 1) + " / " + pages, 0xffff55);
        for (int i = 0; i < 9 && page * 9 + i < lines.size(); i++) {
            drawString(mc.fontRenderer, lines.get(page * 9 + i), left + 8, top + 22 + i * 11, 0xffffff);
        }
        if (page > 0) button(3, 0, 130, 96, "Previous");
        button(1, 100, 130, 108, "Back");
        if (page + 1 < pages) button(4, 212, 130, 96, "Next");
    }

    private static String reason(Reason reason) {
        switch (reason) {
            case PENDING: return "Waiting for provider";
            case NOT_REGISTERED: return "Not drawn";
            case READ_FAILED: return "Provider read failed";
            case DRAW_FAILED: return "Drawing failed";
            case MEASURE_FAILED: return "Measurement failed";
            case HIDDEN: return "Hidden by setting";
            case FULL: return "Hidden because full";
            case DRAWN: return "Drawn by JSB";
            case LOCKED: return "New entry held by lock";
            case ABSENT: return "Resource unavailable";
            case ORIGINAL: return "Original HUD";
            case FOOD_CLAIM: return "Food hidden by integration";
            case NO_ANCHOR: return "Original shield needs armor";
            case UNVERIFIED: return "Potion Core hook unavailable";
            case UNAVAILABLE: return "Definition unavailable";
            case NOT_GRANTED: return "No display grant this frame";
            case SAMPLE: return "Editor sample";
            case MOD_MISSING: return "Integration missing";
            case ZERO: return "Hidden at zero";
            case CANCELED: return "Canceled externally";
            case NO_FRAME: return "No live frame";
            case UNKNOWN: return "Not drawn. Cause unknown";
            default: return reason.name().replace('_', ' ');
        }
    }

    private String hover() {
        if (!issues && enabled) {
            for (GuiButton button : controls) {
                if (!button.isMouseOver()) continue;
                if (button.id == 3) return "Previous entry. Wraps to last.";
                if (button.id == 4) return "Next entry. Wraps to first.";
                if (button.id == 5) return "Copies all entries and warnings to your clipboard.";
            }
        }
        return null;
    }

    private String policy(HudTrace.Row row) {
        if (!row.registered) return "No active visibility rule";
        if (row.requested == null) return "Join a survival world for live readings.";
        String owner = row.requested + " (" + DiagnosticReport.ownerSource(draft, row) + ")";
        String rule;
        switch (row.rule) {
            case HIDE_FULL: rule = "Hide when full"; break;
            case HIDE_ZERO: rule = "Hide zero"; break;
            case AVAILABLE: rule = "When available"; break;
            case ALWAYS: rule = "Always"; break;
            case ABSORPTION: rule = draft.preview.bonus.name(); break;
            default: return "Setting: " + owner;
        }
        String origin = DiagnosticReport.ruleSource(draft, row);
        return owner + " / " + rule + (origin == null ? "" : " (" + origin + ")");
    }

    private void details() {
        HudTrace.Row row = shown.rows.get(selected);
        button(3, 0, 24, 38, "<");
        button(4, 270, 24, 38, ">");
        String title = (ids.indexOf(selected) + 1) + "/" + ids.size() + "  " + selected;
        if (mc.fontRenderer.getStringWidth(title) > 224) title = mc.fontRenderer.trimStringToWidth(title, 210) + "...";
        line(30, title, 0xffff55);
        String status = row.registered ? "Registered" : "Not registered";
        String amount = row.value.state == Reading.State.AVAILABLE ? " / " + row.amount() : "";
        line(47, "Provider " + row.source + " / " + status + amount, 0xffffff);
        line(59, policy(row), 0xffffff);
        String result = reason(row.reason);
        if (row.owner != null && row.owner != row.requested) result += " / " + row.owner;
        line(71, result + (row.reserved ? " / Space reserved" : " / Space released"), 0x55ffff);
        line(83, "Spacing " + draft.preview.spacingFor(selected) + " ("
                + DiagnosticReport.origin(draft, selected, "spacing") + ")", 0xffffff);
        String context = samples ? "Preview samples" : "";
        if (row.fallbackFill || row.fallbackFrame) {
            line(95, context + "  Texture fallback: " + (row.fallbackFill ? "fill " : "") + (row.fallbackFrame ? "frame" : ""), 0xff9999);
        } else if (samples) line(95, context, 0xcccccc);
        else if (row.reason == Reason.DRAWN) line(95, "Other mods may cover this row.", 0xcccccc);
        button(5, 48, 109, 212, "Copy Diagnostic Report");
        line(132, "All entries. No player names, paths or HUD values.", 0x55ffff);
    }

    void draw(int x, int y, int mx, int my, float ticks, boolean simulated, boolean inWorld) {
        left = x;
        top = y - 21;
        controls.clear();
        snapshot(simulated, inWorld);
        drawRect(left - 4, top - 1, left + 312, top + 156, 0xef151515);
        if (issues) warnings();
        else {
            button(0, 0, 1, 122, enabled ? "Diagnostics: ON" : "Diagnostics: OFF");
            if (!warnings.isEmpty()) button(2, 124, 1, 84, "Warnings " + warnings.size());
            button(1, 210, 1, 98, "Back to editor");
            if (enabled) details();
            else {
                line(43, "Local HUD diagnostics", 0xffff55);
                line(65, "Turn on to inspect entries and hidden bars.", 0xffffff);
                line(80, "Your choice lasts until Minecraft closes.", 0xffffff);
                line(110, "Nothing is sent or copied automatically.", 0x55ffff);
            }
        }
        for (GuiButton b : controls) b.drawButton(mc, mx, my, ticks);
        if (enabled && !issues) {
            String hint = feedback == null ? hover() : feedback;
            if (hint != null) line(144, hint, 0xffffff);
        }
    }
}

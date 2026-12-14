package com.mahghuuuls.justsomebars.client.editor;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.config.HudFiles;
import com.mahghuuuls.justsomebars.config.LayoutDraft;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.HudGroups.Anchor;
import com.mahghuuuls.justsomebars.core.HudGroups.Box;
import com.mahghuuuls.justsomebars.core.HudGroups.Group;
import com.mahghuuuls.justsomebars.core.HudGroups.Growth;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.ProviderRow;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LayoutScreen extends GuiScreen {
    private static final String[] FIELDS = {"X", "Y", "Width", "Height", "Icon", "Text %", "Gap"};
    private final GuiScreen parent;
    private final LayoutDraft draft;
    private final SurvivalLayout live;
    private final Map<String, Entry.Side> sides = new HashMap<>();
    private final Map<String, String> labels = new HashMap<>();
    private final GuiTextField[] fields = new GuiTextField[FIELDS.length];
    private String selected = MeterDrawing.HEALTH.id;
    private boolean flip, inspect, reorder, diagnostics, all, global, bottom;
    private int percent, left, top, focus = -1;
    private String error = "", warning = "";
    private HudGroups.Frame frame;
    private List<String> entries = new ArrayList<>();
    private Drag drag;
    private boolean fieldEdited;

    public LayoutScreen(GuiScreen parent, HudFiles files, SurvivalLayout live, boolean diagnostics) {
        this.parent = parent;
        this.live = live;
        this.diagnostics = diagnostics;
        this.draft = new LayoutDraft(files);
        if (parent != null) percent = 50;
    }

    public SurvivalLayout preview() { return draft.preview; }

    public int value(int real, int max) {
        return percent == 0 ? real : Math.round(max * (percent / 100F));
    }

    public int air(int real) {
        if (real >= 300 && !all) return real;
        return real >= 300 && percent == 0 ? 150 : value(real, 300);
    }

    public HealthFrame sample(HealthFrame real) {
        if (!all && percent == 0) return real;
        float max = (float) real.reading().high;
        return HealthFrame.capture(real.owner, percent == 0 ? real.current : max * percent / 100,
                max, all && real.absorption == 0 ? 4 : real.absorption);
    }

    public ProviderRow sample(ProviderRow row) {
        Reading r = row.reading;
        if (r.state != Reading.State.AVAILABLE || (!all && row.opacity <= 0)
                || percent == 0 && row.opacity > 0) return row;
        double ratio = (percent == 0 ? 50 : percent) / 100.0;
        double amount = r.low + ratio * (r.high - r.low);
        if (r.range == Reading.Range.NONE) return row.sample(Reading.number(r.value * ratio));
        return row.sample(r.range == Reading.Range.MAXIMUM ? Reading.resource(amount, r.high)
                : Reading.scaled(amount, r.low, r.high));
    }

    public void record(Entry entry, MeterPlan plan) {
        sides.put(entry.id, entry.side);
        labels.put(entry.id, entry.label);
        if (plan.textOverflow) warning = "Text too large for " + entry.label;
        else if (plan.iconOverlap) warning = "Icon overlaps row on " + entry.label;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void initGui() {
        Keyboard.enableRepeatEvents(true);
        left = (width - 308) / 2;
        top = bottom ? height - 148 : 4;
        buttonList.clear();
        button(0, 0, 94, "");
        button(96, 0, 86, "");
        button(184, 0, 64, "");
        button(250, 0, 58, "Panel v");
        button(0, 22, 112, "");
        button(114, 22, 82, "");
        button(198, 22, 110, "");
        for (int i = 0; i < fields.length; i++) {
            int x = i < 2 ? i * 48 : 96 + (i - 2) * 42;
            fields[i] = new GuiTextField(i, fontRenderer, left + 1 + x, top + 56, i < 2 ? 46 : 40, 16);
            fields[i].setMaxStringLength(i < 2 ? 6 : 5);
        }
        button(0, 76, 98, "");
        button(100, 76, 116, "");
        button(218, 76, 90, "");
        button(0, 98, 48, "Undo");
        button(50, 98, 48, "Redo");
        button(100, 98, 82, "Reset all");
        button(184, 98, 60, "Discard");
        button(246, 98, 62, "Save");
        focus = -1;
        sync();
    }

    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    private void button(int x, int y, int w, String label) {
        buttonList.add(new GuiButton(buttonList.size(), left + x, top + y, w, 20, label));
    }

    private String groupOf(String id) {
        return preview().groups.groupOf(id, sides.getOrDefault(id, Entry.Side.LEFT));
    }

    private String group() { return groupOf(selected); }
    private Group position() { return preview().groups.get(group()); }

    private void sync() {
        Group g = position();
        Presentation.Spec s = preview().presentation.get(global ? null : selected);
        int[] values = {g.x, g.y, s.width, s.height, s.iconSize, s.textPercent, s.gap};
        for (int i = 0; i < fields.length; i++) fields[i].setText(Integer.toString(values[i]));
    }

    private void move(Anchor anchor, Growth growth, int x, int y) {
        draft.move(group(), anchor, growth, Math.max(-32767, Math.min(x, 32767)),
                Math.max(-32767, Math.min(y, 32767)));
    }

    private void anchor(Anchor a) {
        move(a, a.name().startsWith("TOP") ? Growth.DOWN : Growth.UP, 0, 0);
    }

    @Override protected void actionPerformed(GuiButton button) {
        Group g = position();
        error = "";
        switch (button.id) {
            case 0:
                if (!entries.isEmpty()) selected = entries.get((entries.indexOf(selected) + 1) % entries.size());
                break;
            case 1:
                List<String> groups = new ArrayList<>(preview().groups.names());
                draft.assign(selected, groups.get((groups.indexOf(group()) + 1) % groups.size()));
                break;
            case 2: move(g.anchor, g.growth == Growth.UP ? Growth.DOWN : Growth.UP, g.x, g.y); break;
            case 3: flip = true; break;
            case 4: anchor(Anchor.values()[(g.anchor.ordinal() + 1) % Anchor.values().length]); break;
            case 5: global = !global; break;
            case 6: all = !all; break;
            case 7: percent = percent == 75 ? (mc.player == null ? 25 : 0) : percent + 25; break;
            case 8: diagnostics = !diagnostics; break;
            case 9: reorder = !reorder; break;
            case 10: draft.undo(); break;
            case 11: draft.redo(); break;
            case 12: draft.reset(); break;
            case 13: mc.displayGuiScreen(parent); return;
            case 14:
                try {
                    draft.apply(live);
                    mc.displayGuiScreen(parent);
                    return;
                } catch (IOException | IllegalArgumentException | SecurityException failure) {
                    error = "Unsaved! Check config/justsomebars/player.json";
                }
                break;
            default: break;
        }
        sync();
    }

    private boolean validField() {
        if (focus < 0) return true;
        String text = fields[focus].getText().trim();
        if (text.isEmpty() && focus >= 2) return true;
        try {
            int n = Integer.parseInt(text);
            return focus < 2 ? n >= -32767 && n <= 32767
                    : Presentation.Dimension.values()[focus - 2].accepts(n);
        } catch (NumberFormatException invalid) {
            return false;
        }
    }

    private boolean commitField() {
        if (focus < 0) return true;
        if (!validField()) {
            error = "Invalid " + FIELDS[focus] + ". Correct the number or press Esc.";
            return false;
        }
        String text = fields[focus].getText().trim();
        if (focus < 2) {
            int n = Integer.parseInt(text);
            Group g = position();
            move(g.anchor, g.growth, focus == 0 ? n : g.x, focus == 1 ? n : g.y);
        } else {
            Presentation.Dimension d = Presentation.Dimension.values()[focus - 2];
            draft.editSize(global ? null : selected, d, text.isEmpty() ? null : Integer.valueOf(text), fieldEdited);
        }
        unfocus();
        return true;
    }

    private String fieldHint() {
        if (focus < 2) return "Group offset in pixels (-32767 to 32767). Enter sets.";
        String[] names = {"Bar width", "Bar height", "Icon size", "Label scale", "Row gap"};
        int min = Presentation.Dimension.values()[focus - 2].minimum;
        return names[focus - 2] + " (" + min + " to 32767" + (focus == 5 ? "%" : " px") + ")";
    }

    private void unfocus() {
        fields[focus].setFocused(false);
        focus = -1;
        error = "";
        sync();
    }

    @Override protected void keyTyped(char c, int key) {
        if (focus >= 0) {
            if (key == Keyboard.KEY_ESCAPE) unfocus();
            else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) commitField();
            else {
                GuiTextField field = fields[focus];
                String before = field.getText();
                boolean replacing = field.getSelectionEnd() != field.getCursorPosition();
                if (field.textboxKeyTyped(c, key) && (!before.equals(field.getText())
                        || replacing && (Character.isDigit(c) || isKeyComboCtrlV(key)))) fieldEdited = true;
            }
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (drag != null) return;
        if (key == Keyboard.KEY_SPACE && !Keyboard.isRepeatEvent()) inspect = !inspect;
        if (inspect) return;
        Group g = position();
        int dx = (key == Keyboard.KEY_LEFT ? -1 : key == Keyboard.KEY_RIGHT ? 1 : 0);
        int dy = (key == Keyboard.KEY_UP ? -1 : key == Keyboard.KEY_DOWN ? 1 : 0);
        if (dx != 0 || dy != 0) {
            move(g.anchor, g.growth, g.x + dx, g.y + dy);
            sync();
        }
    }

    private String hit(int x, int y) {
        for (String id : entries) {
            Box b = frame.box(id);
            if (x >= b.left && x < b.left + b.width && y < b.bottom && y >= b.bottom - b.height) return id;
        }
        return null;
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (inspect || button != 0) return;
        if (buttonList.get(13).mousePressed(mc, x, y)) {
            super.mouseClicked(x, y, button);
            return;
        }
        if (focus >= 0 && fields[focus].mouseClicked(x, y, button)) return;
        if (!commitField()) return;
        if (inside(x, y)) {
            for (int i = 0; i < fields.length; i++) {
                if (fields[i].mouseClicked(x, y, button)) {
                    focus = i;
                    fieldEdited = false;
                    fields[i].setCursorPositionEnd();
                    fields[i].setSelectionPos(0);
                    return;
                }
            }
            super.mouseClicked(x, y, button);
            // Forge continues through the button list after dispatch. Move controls only once it returns.
            if (flip) {
                flip = false;
                bottom = !bottom;
                initGui();
            }
            return;
        }
        String id = hit(x, y);
        if (id == null) return;
        selected = id;
        sync();
        drag = new Drag(x, y);
    }

    private boolean inside(int x, int y) {
        return x >= left - 4 && x < left + 312 && y >= top - 3 && y < top + 142;
    }

    @Override protected void mouseReleased(int x, int y, int button) {
        super.mouseReleased(x, y, button);
        if (drag == null || button != 0) return;
        Drag start = drag;
        drag = null;
        if (x == start.x && y == start.y) return;
        if (reorder) {
            String target = hit(x, y);
            if (selected.equals(target)) return;
            if (target == null || !group().equals(groupOf(target))) {
                error = "Drop on another row in the same group.";
                return;
            }
            List<String> members = new ArrayList<>(entries);
            members.removeIf(id -> !group().equals(groupOf(id)));
            int index = members.indexOf(target);
            if (index < 0 || !members.remove(selected)) return;
            members.add(index, selected);
            draft.reorder(members);
        } else {
            Anchor snap = start.near(x, y);
            Group g = position();
            if (snap != null) anchor(snap);
            else move(g.anchor, g.growth, g.x + x - start.x, g.y + y - start.y);
        }
        sync();
    }

    private final class Drag {
        final int x, y;
        final int[] xs = {14, width / 2, width - 14, 14, width - 14, width / 2 - 46, width / 2 + 46};
        final int[] ys = {10, 10, 10, height - 10, height - 10, height - 36, height - 36};

        Drag(int x, int y) { this.x = x; this.y = y; }

        Anchor near(int mx, int my) {
            for (Anchor a : Anchor.values()) {
                int i = a.ordinal();
                if (Math.abs(mx - xs[i]) <= 24 && Math.abs(my - ys[i]) <= 14) return a;
            }
            return null;
        }

        void draw(int mx, int my) {
            if (!reorder) {
                String target = near(mx, my) == null ? "Drop on a box to snap" :
                        "Snap to " + near(mx, my).name().toLowerCase(Locale.ROOT).replace('_', ' ');
                drawCenteredString(fontRenderer, target, width / 2, height / 2 + 12, 0xffffff);
                for (Anchor a : Anchor.values()) {
                    int i = a.ordinal();
                    int color = a == near(mx, my) ? 0xffffff55 : 0xaa55ffff;
                    drawRect(xs[i], 0, xs[i] + 1, height, color);
                    drawRect(xs[i] - 12, ys[i], xs[i] + 13, ys[i] + 1, color);
                    outline(xs[i] - 8, ys[i] - 6, 17, 13, color);
                }
            }
            for (String id : entries) {
                if (reorder ? !id.equals(selected) : !group().equals(groupOf(id))) continue;
                Box box = frame.box(id);
                outline(box.left + mx - x, box.bottom - box.height + my - y, box.width, box.height, 0xffffff55);
            }
        }
    }

    private void outline(int x, int y, int w, int h, int color) {
        drawRect(x, y, x + w, y + 1, color);
        drawRect(x, y + h - 1, x + w, y + h, color);
        drawRect(x, y, x + 1, y + h, color);
        drawRect(x + w - 1, y, x + w, y + h, color);
    }

    private void samples() {
        if (mc.world == null) {
            drawDefaultBackground();
            outline(width / 2 - 91, height - 22, 182, 22, 0xffaaaaaa);
            drawCenteredString(fontRenderer, "Hotbar", width / 2, height - 15, 0xdddddd);
        }
        if (percent == 0) percent = 50;
        ScaledResolution resolution = new ScaledResolution(mc);
        SurvivalLayout.Stack stack = preview().begin(39, null, false, value(12, 20), air(300));
        frame = stack.frame;
        Entry[] examples = {MeterDrawing.HEALTH, MeterDrawing.FOOD, MeterDrawing.AIR};
        Reading[] values = {Reading.resource(value(16, 20), 20), Reading.resource(stack.food, 20),
                Reading.resource(stack.breath, 300)};
        for (int i = 0; i < examples.length; i++) {
            Entry entry = examples[i];
            if (entry == MeterDrawing.AIR && stack.breath == 300) continue;
            Presentation.Spec spec = preview().presentation.get(entry.id);
            MeterPlan plan = MeterDrawing.measure(entry, values[i], spec, resolution.getScaleFactor(), width / 2);
            record(entry, plan);
            frame.add(entry.id, entry.side, i == 2 ? Integer.MAX_VALUE : Integer.MIN_VALUE,
                    plan.outerWidth, spec.height, spec.gap);
        }
        frame.place(width, height, 39, 39);
        for (int i = 0; i < examples.length; i++) {
            Entry entry = examples[i];
            Box box = frame.box(entry.id);
            if (box != null) MeterDrawing.draw(entry, values[i], preview().presentation.get(entry.id),
                    box, resolution, 1, 0);
        }
    }

    private String label(String id) {
        return labels.getOrDefault(id, id.substring(id.indexOf(':') + 1).replace('_', ' '));
    }

    private void caption(int index, String text) {
        GuiButton b = buttonList.get(index);
        b.displayString = fontRenderer.getStringWidth(text) <= b.width - 6 ? text
                : fontRenderer.trimStringToWidth(text, b.width - 14) + "...";
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        if (preview().active() == null || mc.player == null || mc.player.isCreative()
                || mc.player.isSpectator() || mc.gameSettings.hideGUI) samples();
        else frame = preview().active().frame;
        entries = frame.entries();
        if (!entries.contains(selected) && !entries.isEmpty() && drag == null && focus < 0) {
            selected = entries.get(0);
        }
        if (focus < 0) sync();
        if (inspect) {
            drawRect(2, height / 2 - 3, 82, height / 2 + 11, 0xc0000000);
            drawString(fontRenderer, "Space to edit", 5, height / 2, 0xffffff);
            warning = "";
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            String id = entries.get(i);
            Box b = frame.box(id);
            if (b.clipped(width, height)) warning = "Outside screen / " + label(id);
            for (int j = 0; j < i; j++) {
                if (b.intersects(frame.box(entries.get(j)))) warning = "Overlap / " + label(id);
            }
            if (id.equals(selected)) outline(b.left - 1, b.bottom - b.height - 1, b.width + 2, b.height + 2, 0xffffff55);
        }
        if (drag != null && (x != drag.x || y != drag.y)) {
            drag.draw(x, y);
            warning = "";
            return;
        }
        drawRect(left - 4, top - 3, left + 312, top + 142, 0xe0151515);
        Group g = position();
        caption(0, "Row > " + label(selected));
        caption(1, "Join: " + group());
        caption(3, bottom ? "Panel ^" : "Panel v");
        caption(2, "Grow " + g.growth.name().toLowerCase(Locale.ROOT));
        caption(4, "Pin: " + g.anchor.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        caption(5, global ? "Size: global" : "Size: row");
        caption(6, "Show all: " + (all ? "ON" : "OFF"));
        caption(7, percent == 0 ? (all ? "Live + samples" : "Values: live") : "Bars at " + percent + "%");
        caption(8, diagnostics ? "Back to layout" : "Diagnostics");
        caption(9, reorder ? "Drag: reorder" : "Drag: group");
        buttonList.get(14).enabled = validField();
        buttonList.get(10).enabled = draft.canUndo();
        buttonList.get(11).enabled = draft.canRedo();
        for (int i = 0; i < fields.length; i++) {
            drawString(fontRenderer, FIELDS[i], fields[i].x, top + 45, 0xdddddd);
            fields[i].drawTextBox();
        }
        String hint = focus >= 0 ? fieldHint()
                : reorder ? "Drag onto a row in this group. Space hides controls."
                : "Drag to pins. Arrows nudge. Space hides controls.";
        if (diagnostics) hint = "Diagnostics / " + width + " x " + height + " GUI px / " + entries.size() + " slots incl. reserved";
        drawString(fontRenderer, hint, left, top + 121, 0xffffff);
        String status = !error.isEmpty() ? error : warning;
        if (status.isEmpty()) {
            if (focus >= 2) status = "Enter sets size. Clear to inherit " + (global ? "defaults." : "the base size.");
            else if (all) status = (draft.canUndo() ? "Unsaved / " : "") + "Hidden values are samples.";
            else status = draft.canUndo() ? "Unsaved / Save applies the layout."
                    : "HUD layout / Join moves a row. X, Y move its group.";
        }
        drawString(fontRenderer, fontRenderer.trimStringToWidth(status, 306), left, top + 132,
                !error.isEmpty() || !warning.isEmpty() ? 0xff7777 : 0x55ffff);
        warning = "";
        super.drawScreen(x, y, ticks);
        for (GuiButton b : buttonList) {
            if (!b.isMouseOver()) continue;
            if (!b.enabled) drawHoveringText(b.id == 10 ? "Edit the layout first."
                    : b.id == 11 ? "Undo an edit first." : "Fix the number or press Esc.", x, y);
            else if (b.id == 0 && b.displayString.endsWith("...")) drawHoveringText(selected, x, y);
        }
    }
}

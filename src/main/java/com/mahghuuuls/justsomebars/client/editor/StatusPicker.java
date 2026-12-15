package com.mahghuuuls.justsomebars.client.editor;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Definition;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Value;
import com.mahghuuuls.justsomebars.config.LayoutDraft;
import com.mahghuuuls.justsomebars.core.StatusKey;
import com.mahghuuuls.justsomebars.core.StatusKey.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

import java.util.*;
import java.util.function.Consumer;

/** Subpanel of the editor. Search and examples never enter the layout transaction. */
final class StatusPicker extends Gui {
    private static final int PAGE = 3;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final StatusBoard board;
    private final LayoutDraft draft;
    private final Consumer<String> edit;
    private final Map<GuiButton, Runnable> actions = new LinkedHashMap<>();
    private GuiTextField query;
    private Kind filter;
    private int x, y, page;
    private boolean selectedOnly;
    private int sample;
    private String sampleId;
    private static final String[] EXAMPLES = {"Live", "Full", "Half", "Zero", "Absent", "Paused", "Untimed"};
    private int duration = 5;

    String sampleName(String id) { return EXAMPLES[id.equals(sampleId) ? sample : 0]; }
    void cycleSample(String id) {
        sample = id.equals(sampleId) ? (sample + 1) % EXAMPLES.length : 1;
        sampleId = id;
    }
    int duration() { return duration; }
    void cycleTime(String id) {
        if (!id.equals(sampleId) || sample == 0) { sampleId = id; sample = 2; }
        duration = duration == 5 ? 20 : duration == 20 ? 0 : 5;
    }
    private String notice = "", tip;
    private int mx, my;
    private float ticks;
    boolean open;

    StatusPicker(LayoutDraft draft, StatusBoard board, Consumer<String> edit) {
        this.draft = draft;
        this.board = board;
        this.edit = edit;
    }

    void init(int left, int top) {
        x = left;
        y = top - 21;
        String saved = query == null ? "" : query.getText();
        query = new GuiTextField(51, mc.fontRenderer, x + 2, y + 24, 153, 16);
        query.setMaxStringLength(256);
        query.setText(saved);
        query.setFocused(open);
        actions.clear();
    }

    void show() {
        open = true;
        query.setFocused(true);
        notice = "";
        actions.clear();
    }

    private final List<StatusKey> matches = new ArrayList<>();
    private int revision = -1, catalogRevision = -1;
    private void reset() { page = 0; notice = ""; revision = -1; }

    private void filter(Map<String, Definition> defs) {
        if (revision == draft.preview.revision() && catalogRevision == board.catalogRevision()) return;
        catalogRevision = board.catalogRevision();
        revision = draft.preview.revision();
        matches.clear();
        Set<String> keys = new TreeSet<>(draft.preview.selections);
        if (!selectedOnly) keys.addAll(defs.keySet());
        for (String id : keys) {
            StatusKey key = StatusKey.parse(id);
            Definition def = defs.get(id);
            if (key != null && (filter == null || filter == key.kind)
                    && key.matches(def == null ? "" : def.entry.label, query.getText())) matches.add(key);
        }
    }

    private void manual() {
        StatusKey key = StatusKey.of(filter, query.getText().trim());
        if (key == null) {
            notice = filter == null ? "Choose a kind first." : "Enter an exact ID without spaces.";
            return;
        }
        if (draft.preview.selections.contains(key.key)) {
            notice = "Already selected.";
            return;
        }
        draft.set(key.key, "selected", "true");
        selectedOnly = true;
        reset();
        notice = board.definitions().containsKey(key.key) ? "Added to draft." : "Unverified. Check kind and ID.";
    }

    void key(char c, int code) {
        if (code == Keyboard.KEY_ESCAPE) open = false;
        else if (code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) manual();
        else if (code == Keyboard.KEY_NEXT) page++;
        else if (code == Keyboard.KEY_PRIOR) page = Math.max(0, page - 1);
        else if (query.textboxKeyTyped(c, code)) reset();
    }

    void click(int px, int py, int button) {
        if (button != 0) return;
        query.mouseClicked(px, py, button);
        for (Map.Entry<GuiButton, Runnable> action : actions.entrySet()) {
            if (action.getKey().mousePressed(mc, px, py)) {
                action.getKey().playPressSound(mc.getSoundHandler());
                action.getValue().run();
                actions.clear();
                return;
            }
        }
    }

    private void button(int dx, int dy, int width, String label, boolean enabled, String hint, Runnable task) {
        GuiButton control = new GuiButton(actions.size(), x + dx, y + dy, width, 20, label);
        control.enabled = enabled;
        control.drawButton(mc, mx, my, ticks);
        if (control.isMouseOver()) tip = hint;
        actions.put(control, task);
    }

    private void text(String label, int dx, int dy, int width, int color) {
        String shown = mc.fontRenderer.getStringWidth(label) > width
                ? mc.fontRenderer.trimStringToWidth(label, width - 9) + "..." : label;
        drawString(mc.fontRenderer, shown, x + dx, y + dy, color);
    }

    String draw(int mouseX, int mouseY, float partial) {
        mx = mouseX;
        my = mouseY;
        ticks = partial;
        tip = null;
        actions.clear();
        drawRect(x - 4, y - 2, x + 312, y + 157, 0xff121720);
        text("Statusworks", 2, 6, 91, 0xffdd77);
        button(96, 0, 113, selectedOnly ? "Selected only" : "All entries", true,
                "Switch between all and selected definitions", () -> { selectedOnly = !selectedOnly; reset(); });
        button(211, 0, 97, "Back to editor", true, "Keep draft. Press Space in the editor to see the HUD.", () -> open = false);
        query.drawTextBox();
        if (query.getText().isEmpty()) text("Search name or ID", 10, 28, 141, 0x9099a4);
        button(159, 22, 80, filter == null ? "All kinds" : filter.wire(), true, "Cycle through entry kinds", () -> {
            filter = filter == null ? Kind.POOL : filter == Kind.MARK ? null : Kind.values()[filter.ordinal()+1];
            reset();
        });
        StatusKey exact = StatusKey.of(filter, query.getText().trim());
        boolean added = exact != null && draft.preview.selections.contains(exact.key);
        button(241, 22, 67, added ? "Added" : "Add ID", exact != null && !added,
                added ? "Already selected. Remove it from the list to undo." : "Select a kind and type its exact ID, e.g. pack:ward", this::manual);
        Map<String, Definition> defs = board.definitions();
        filter(defs);
        int pages = Math.max(1, (matches.size() + PAGE - 1) / PAGE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PAGE && page * PAGE + i < matches.size(); ++i) {
            StatusKey key = matches.get(page * PAGE + i);
            drawRow(key, defs.get(key.key), 45 + i * 23);
        }
        if (matches.isEmpty()) {
            text(board.message().isEmpty() ? "No matching entries." : board.message(), 3, 57, 302, 0xffffff);
            text("Choose a kind and enter an ID to add it manually.", 3, 75, 302, 0xcccccc);
        }
        button(0, 116, 42, "<", page > 0, "Previous page", () -> page--);
        text((page + 1) + " / " + pages, 49, 122, 61, 0xffffff);
        button(112, 116, 42, ">", page + 1 < pages, "Next page", () -> page++);
        button(158, 116, 72, "Undo", draft.canUndo(), "Undo last editor change", () -> {draft.undo(); notice = "";});
        button(232, 116, 76, "Redo", draft.canRedo(), "Redo last editor change", () -> {draft.redo(); notice = "";});
        text(notice.isEmpty() ? draft.preview.selections.size() + " selected. Preview in editor (Space)" : notice,
                1, 142, 205, 0x77eeee);
        text("Save in editor", 219, 142, 88, 0xffdd77);
        return tip;
    }

    private void drawRow(StatusKey key, Definition def, int dy) {
        boolean selected = draft.preview.selections.contains(key.key);
        String status;
        switch (board.state(key)) {
            case PRESENT: status = "Active"; break;
            case ABSENT: status = "Inactive"; break;
            case PENDING: status = "Waiting for sync"; break;
            default: status = "Unavailable here";
        }
        if (board.failed(key.key)) status = "Read failed";
        String name = def == null ? key.id : def.entry.label;
        drawRect(x, y + dy, x + 198, y + dy + 21, selected ? 0xff183944 : 0xff202833);
        text(name.equalsIgnoreCase(key.kind.wire()) ? name : key.kind.wire() + " / " + name,
                3, dy + 1, 190, selected ? 0x77eeee : 0xffffff);
        text(def == null ? status : status + " / " + key.id, 3, dy + 11, 190, 0xbbc8d9);
        if (mx >= x && mx < x + 198 && my >= y + dy && my < y + dy + 21) {
            if (def != null && def.hidden) tip = "Hidden in Statusworks. Add to show here.";
            else if (mc.fontRenderer.getStringWidth(status + " / " + key.id) > 190) tip = key.id;
            else tip = def == null ? "Saved until this definition is available."
                    : "Active".equals(status) ? "Your player has this entry now." : "Can be selected before it becomes active.";
        }
        button(200, dy, 60, selected ? "Remove" : "Add", true,
                selected ? "Return this entry to Statusworks" : "Use this entry in Just Some Bars", () -> {
            draft.set(key.key, "selected", Boolean.toString(!selected));
            notice = selected ? "Removed. Styling kept." : "Added. Edit to preview and style.";
        });
        button(262, dy, 46, "Edit", selected && def != null,
                def == null ? "Wait for sync or remove and recheck the ID." : "Select first, then edit with samples", () -> {
            open = false;
            sampleId = key.key;
            sample = board.state(key) == StatusBoard.State.ABSENT ? 2 : 0;
            edit.accept(key.key);
        });
    }

    List<Value> preview(Definition def, List<Value> live, boolean all, int percent) {
        if (live == null && board.state(def.key) != StatusBoard.State.ABSENT) return null;
        int sample = def.key.key.equals(sampleId) ? this.sample : 0;
        if (sample == 4) return null;
        if (sample == 0 && percent < 0 && !all) return live;
        int value = sample == 1 ? 100 : sample == 3 ? 0 : sample != 0 || percent < 0 ? 50 : percent;
        String label = sample == 5 ? "Paused" : "Sample";
        String time = sample == 6 || duration == 0 ? "" : " " + duration + "s";
        switch (def.key.kind) {
            case POOL: return Collections.singletonList(new Value(Reading.resource(value, 100), label, label, sample == 5));
            case STATUS: return Collections.singletonList(new Value(Reading.resource(value / 25, 4), label + time, label, sample == 5));
            case COOLDOWN: return Collections.singletonList(new Value(sample == 6 ? null : Reading.resource(value / 5, 20), label + " (s)", label, sample == 5));
            default: return Arrays.asList(new Value(sample == 6 ? null : Reading.resource(value / 5, 20), label + " To A"),
                    new Value(null, "From B"));
        }
    }
}

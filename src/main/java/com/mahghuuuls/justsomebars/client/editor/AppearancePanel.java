package com.mahghuuuls.justsomebars.client.editor;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.client.XpDrawing;
import com.mahghuuuls.justsomebars.core.XpLevel;
import net.minecraft.client.renderer.GlStateManager;
import com.mahghuuuls.justsomebars.api.v1.Feedback.Effect;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.config.ColorStops;
import com.mahghuuuls.justsomebars.config.LayoutDraft;
import com.mahghuuuls.justsomebars.core.FeedbackSample;
import com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.LabelFormat;
import com.mahghuuuls.justsomebars.core.MeterEffects;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.ProviderRow;
import com.mahghuuuls.justsomebars.core.StyleBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Controls over the existing layout transaction. Settings are resolved again after each edit. */
final class AppearancePanel extends Gui {
    interface Actions {
        void select(String id);
        void flip();
        void show();
        void level();
    }

    private static final String ARMOR = "justsomebars:armor", TOUGH = "justsomebars:toughness",
            SHIELD = "justsomebars:magic_shielding";
    private static final String[] TABS = {"Layout", "Display", "Style", "Colors", "Effects", "Trail", "XP Level"};
    private static final int[] TAB_WIDTHS = {42, 46, 36, 40, 46, 34, 52};
    private String xpStatus = "";
    private static final String[] TARGETS = {"color", "background", "border", "text", "trailColor"};
    private static final String[] NAMES = {"Fill", "Track", "Frame", "Text", "Trail"};
    private final Minecraft mc = Minecraft.getMinecraft();
    private final LayoutDraft draft;
    StatusPicker picker;
    private final StyleBook styles;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, Reading> readings = new LinkedHashMap<>();
    private final List<Control> controls = new ArrayList<>();
    boolean foodClaimed, shieldAvailable;
    private int left, top, tab, target, index, sampleRevision;
    private ColorStops cachedStops;
    private String stopsSource;
    private String id, message, prompt, initialText;
    private boolean global;
    private GuiTextField input;
    private Consumer<String> submit;
    private FeedbackSample sample;
    private String sampleId;
    private final Presentation sampleSize = new Presentation();

    AppearancePanel(LayoutDraft draft, StyleBook styles) {
        this.draft = draft;
        this.styles = styles;
        describe(MeterDrawing.HEALTH, Reading.resource(18, 20));
        describe(MeterDrawing.BONUS, Reading.scaled(4, 0, 20));
        describe(MeterDrawing.FOOD, Reading.resource(15, 20));
        describe(MeterDrawing.MOUNT, Reading.resource(30, 60).withDamageTrail());
        describe(MeterDrawing.AIR, Reading.resource(150, 300));
        for (String rating : new String[]{ARMOR, TOUGH, SHIELD}) readings.put(rating, Reading.number(0));
    }

    void describe(Entry entry, Reading value) {
        entries.put(entry.id, entry);
        readings.put(entry.id, value);
    }

    MeterEffects.Frame marker(Entry entry, Reading value) {
        boolean bar = MeterPlan.resolve(entry, value, draft.preview.presentation.get(entry.id)) != Entry.Mode.VALUE;
        return draft.preview.effects.new Clock(entry.id).sample(this, value, bar, false, 0);
    }

    void init(int x, int y) {
        left = x;
        top = y;
        input = null;
        message = null;
        controls.clear();
    }

    boolean xpTab() { return tab == 6; }
    boolean layout() { return tab == 0; }
    boolean valid() { return input == null || message == null; }
    String problem() {
        if (message != null) return message;
        if (tab == 2) {
            for (Style.Kind kind : Style.Kind.values()) {
                String row = global ? null : id;
                String saved = draft.preview.styles.selected(kind, row);
                if (!saved.equals(MeterDrawing.effective(kind, row))) {
                    return "Using fallback / missing " + name(kind.name()) + " " + saved;
                }
            }
        }
        if (tab == 6) return null;
        if (overlayConflict()) return "Overlay needs a health bar. Fix in Display.";
        if (conflict()) return "Original shielding needs original armor. See Display.";
        return null;
    }

    private String rangeInfo() {
        Reading r = readings.get(id);
        if (r == null || r.state != Reading.State.AVAILABLE) return "Waiting for a reading.";
        if (r.range == Reading.Range.NONE) return "Number only / no range";
        String text = r.range == Reading.Range.MAXIMUM ? "Resource " : "Display scale ";
        return text + numberText(r.low) + " to " + numberText(r.high);
    }

    private static String numberText(double value) {
        return value == (long) value ? Long.toString((long) value) : Double.toString(value);
    }

    private boolean overlayConflict() {
        return draft.preview.owner(MeterDrawing.HEALTH.id, Display.BARS) == Display.BARS
                && draft.preview.bonus == com.mahghuuuls.justsomebars.core.HealthFrame.Bonus.OVERLAY
                && draft.preview.presentation.get(MeterDrawing.HEALTH.id).mode == Entry.Mode.VALUE;
    }

    private boolean conflict() {
        return shieldAvailable && draft.preview.owner(SHIELD, null) == Display.ORIGINAL
                && draft.preview.owner(ARMOR, Display.HIDDEN) != Display.ORIGINAL;
    }

    String hint() {
        if (input != null) return prompt + "   Enter confirms. Esc cancels.";
        if (xpTab()) return "* Custom. Right-click to inherit defaults.";
        return "* Override. Right-click to inherit. Save * = unsaved.";
    }

    String status(boolean edited) {
        if (xpTab()) return xpStatus;
        if (id.equals(MeterDrawing.FOOD.id) && foodClaimed) return "Hunger is managed by the food mod.";
        if (draft.preview.pending(id)) return "New entry / enable it or unlock in Defaults.";
        if (input != null) return prompt.equals("Hex color") ? "#RRGGBB or #AARRGGBB" : "";
        if (tab == 3) return "Pick a color or enter #RRGGBB / #AARRGGBB.";
        if (provider() && owner() == Display.ORIGINAL) return "Original needs a HUD from the provider.";
        if (owner() == Display.HIDDEN && tab == 1) return "Hidden even during shortage flashes.";
        if (tab == 1 && com.mahghuuuls.justsomebars.core.StatusKey.parse(id) != null)
            return "Tests are temporary. Space reveals the HUD.";
        if (tab == 1) return "Fixed keeps a hidden row's space. Compact closes it.";
        if (tab == 2) return global ? "Global styles apply to rows without overrides." : rangeInfo();
        if (rating() && tab >= 4) return "Ratings have no bar or damage trail.";
        if (tab == 4 && !provider()) return "Flash, fade and pulse need a provider row.";
        if (tab >= 4 && owner() != Display.BARS) return "Choose Bars in Display to preview effects.";
        if (tab >= 4 && draft.preview.effects.preset() == Preset.OFF) return "Effects off. Your settings are kept.";
        if (tab == 4) return "Try effects on the sample. Marker = threshold.";
        if (tab == 5) return "Preview shows the delayed part of a loss.";
        return edited ? "Unsaved changes" : "Space hides controls";
    }

    private static final class Control {
        final GuiButton button;
        final Runnable action, clear;

        Control(GuiButton button, Runnable action, Runnable clear) {
            this.button = button;
            this.action = action;
            this.clear = clear;
        }
    }

    private void add(int x, int y, int width, String label, Runnable action, Runnable clear) {
        String caption = mc.fontRenderer.getStringWidth(label) <= width - 6 ? label
                : mc.fontRenderer.trimStringToWidth(label, width - 14) + "...";
        GuiButton b = new GuiButton(100 + controls.size(), left + x, top + y, width, 20, caption);
        controls.add(new Control(b, action, clear));
    }

    private void cell(int i, String caption, Runnable action, Runnable clear) {
        add(i % 3 * 104, 23 + i / 3 * 23, 100, caption, action, clear);
    }

    private String mark(String row, String key) { return draft.personal(row, key) ? "*" : ""; }
    private String get(String key, String fallback) { return draft.value(id, key, fallback); }

    private static String name(String s) {
        String text = s.toLowerCase(Locale.ROOT).replace('_', ' ');
        if (text.isEmpty()) return text;
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private void cycle(int slot, String row, String key, String title, String fallback, String... values) {
        String value = draft.value(row, key, fallback);
        int next = (Arrays.asList(values).indexOf(value) + 1) % values.length;
        String shown = value.equals("true") ? "On" : value.equals("false") ? "Off" : name(value);
        if (key.equals("spacing") && shown.equals("Automatic")) shown = "Auto";
        if (key.equals("content") && shown.equals("Current max")) shown = "Current / max";
        if (key.equals("format") && shown.equals("Automatic")) shown = "Auto";
        if (key.equals("content") && shown.equals("Current / max")) shown = "Now / max";
        cell(slot, mark(row, key) + title + shown, () -> draft.set(row, key, values[next]),
                () -> draft.set(row, key, null));
    }

    private void toggle(int slot, String key, String title, boolean fallback) {
        cycle(slot, id, key, title + " ", Boolean.toString(fallback), "true", "false");
    }

    private void edit(String label, String initial, Consumer<String> commit) {
        input = new GuiTextField(55, mc.fontRenderer, left + 105, top + 71, 98, 16);
        input.setMaxStringLength(10);
        initialText = initial;
        input.setText(initial);
        input.setFocused(true);
        input.setSelectionPos(0);
        submit = commit;
        prompt = label;
    }

    private void number(int slot, String key, String label, int initial, int min, int max) {
        String value = get(key, Integer.toString(initial));
        cell(slot, mark(id, key) + label + " " + value, () -> edit(label, value, s -> {
            int n = Integer.parseInt(s);
            if (n < min || n > max) throw new IllegalArgumentException();
            draft.set(id, key, Integer.toString(n));
        }), () -> draft.set(id, key, null));
    }

    boolean key(char c, int keyCode) {
        if (input == null) return false;
        message = null;
        if (keyCode == Keyboard.KEY_ESCAPE) input = null;
        else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            try {
                if (!initialText.equals(input.getText())) submit.accept(input.getText().trim());
                input = null;
            } catch (IllegalArgumentException bad) {
                message = "Invalid " + prompt + ". Check the value.";
            }
        } else input.textboxKeyTyped(c, keyCode);
        return true;
    }

    boolean click(int x, int y, int button) {
        if (input != null) {
            if (x >= left + 184 && x < left + 244 && y >= top + 96 && y < top + 116) return false;
            input.mouseClicked(x, y, button);
            input.setFocused(true);
            return true;
        }
        for (Control control : controls) {
            if (!control.button.mousePressed(mc, x, y)) continue;
            message = null;
            if (button == 0) control.action.run();
            else if (button == 1 && control.clear != null) control.clear.run();
            control.button.playPressSound(mc.getSoundHandler());
            return true;
        }
        return false;
    }

    private boolean rating() { return id.equals(ARMOR) || id.equals(TOUGH) || id.equals(SHIELD); }
    private boolean bonus() { return id.equals(MeterDrawing.BONUS.id); }
    private boolean provider() { return !id.startsWith("justsomebars:"); }
    private String ownerKey() { return bonus() ? MeterDrawing.HEALTH.id : id; }

    private Display owner() {
        Display fallback = id.equals(SHIELD) && draft.preview.owner(ARMOR, Display.HIDDEN) == Display.ORIGINAL
                ? Display.ORIGINAL : id.equals(ARMOR) || id.equals(TOUGH) ? Display.HIDDEN : Display.BARS;
        return draft.preview.owner(ownerKey(), fallback);
    }

    private void display() {
        if (draft.preview.pending(id)) cell(0, "New: Enable", () -> draft.enable(id), null);
        if (!bonus() && !(foodClaimed && id.equals(MeterDrawing.FOOD.id)) && !draft.preview.pending(id)) {
            String[] owners = id.equals(TOUGH) ? new String[]{"BARS", "HIDDEN"}
                    : new String[]{"BARS", "ORIGINAL", "HIDDEN"};
            cycle(0, id, "owner", "Show ", owner().name(), owners);
        }
        cycle(1, null, "spacing", "All gaps ", "AUTOMATIC", "AUTOMATIC", "FIXED", "COMPACT");
        cycle(2, id, "spacing", "Gap ", draft.value(null, "spacing", "AUTOMATIC"), "AUTOMATIC", "FIXED", "COMPACT");
        if (rating() || id.equals(MeterDrawing.AIR.id)) toggle(3, "always", "Always", false);
        com.mahghuuuls.justsomebars.core.StatusKey key = com.mahghuuuls.justsomebars.core.StatusKey.parse(id);
        if (key != null) {
            toggle(8, "textAbove", "Text above", false);
            cell(5, "Test " + picker.sampleName(id), () -> picker.cycleSample(id), null);
            if (key.kind == com.mahghuuuls.justsomebars.core.StatusKey.Kind.STATUS) {
                cell(6, "Test time " + picker.duration() + "s", () -> picker.cycleTime(id), null);
            }
        }
        if ((provider() || key != null) && readings.get(id).range == Reading.Range.MAXIMUM) {
            toggle(3, "hideFull", "Hide full", entries.get(id).hideWhenFull);
        }
        if (rating() || com.mahghuuuls.justsomebars.core.StatusKey.parse(id) != null
                || entries.get(id) != null && entries.get(id).icon != null) toggle(4, "icon", "Icon", true);
        if (bonus() || id.equals(MeterDrawing.HEALTH.id)) {
            cycle(5, null, "absorption", "Bonus ", "BESIDE", "BESIDE", "SEPARATE", "OVERLAY", "HIDDEN");
        }
        if (overlayConflict()) {
            cell(6, "Use health bar", () -> draft.set(MeterDrawing.HEALTH.id, "mode", "INSIDE"), null);
            cell(7, "Bonus beside", () -> draft.set(null, "absorption", "BESIDE"), null);
        } else if (conflict()) {
            cell(6, "Restore armor", () -> draft.set(ARMOR, "owner", "ORIGINAL"), null);
            cell(7, "JSB shielding", () -> draft.set(SHIELD, "owner", "BARS"), null);
        }
    }

    private void texture(int slot, Style.Kind kind) {
        String row = global ? null : id;
        String key = kind.name().toLowerCase(Locale.ROOT);
        String current = draft.preview.styles.selected(kind, row);
        List<Style> choices = new ArrayList<>(styles.available(kind));
        Style def = styles.find(kind, current);
        Style next = choices.get((choices.indexOf(def) + 1) % choices.size());
        String caption = def == null ? "Missing" : def.label;
        cell(slot, mark(row, key) + name(key) + " " + caption, () -> draft.set(row, key, next.id),
                () -> draft.set(row, key, null));
    }

    private void style() {
        Entry entry = entries.get(id);
        Reading reading = readings.get(id);
        cell(0, global ? "Scope: global" : "Scope: row", () -> global = !global, null);
        if (global || !rating() && reading != null && reading.range != Reading.Range.NONE) {
            texture(1, Style.Kind.FILL);
            texture(2, Style.Kind.FRAME);
        }
        if (global) return;
        if (entry != null && reading.range != Reading.Range.NONE && entry.modes.size() > 1) {
            String[] modes = entry.modes.stream().map(Enum::name).toArray(String[]::new);
            cycle(3, id, "mode", "Mode ", entry.preferred.name(), modes);
        }
        if (!bonus() && reading != null && reading.range != Reading.Range.NONE) {
            String[] contents = Arrays.stream(Presentation.Content.values()).filter(c -> LabelFormat.eligible(c, reading))
                    .map(Enum::name).toArray(String[]::new);
            cycle(4, id, "content", "Text ", "CURRENT", contents);
        }
        cycle(5, id, "format", "Digits ", "AUTOMATIC", "AUTOMATIC", "EXACT", "COMPACT");
    }

    private void colors() {
        if (rating()) target = 3;
        String key = TARGETS[target];
        Entry entry = entries.get(id);
        String base = target == 0 && entry != null ? String.format(Locale.ROOT, "#%06X", entry.rgb & 0xffffff)
                : target == 1 ? String.format(Locale.ROOT, "#%06X", MeterDrawing.background(entry) & 0xffffff) : target == 4 ? "#FFEEEE" : "#FFFFFF";
        boolean gradient = target == 0 && !get("tint", "SOLID").equals("SOLID");
        String source = get("stops", ColorStops.DEFAULT);
        if (!source.equals(stopsSource)) {
            cachedStops = new ColorStops(source);
            stopsSource = source;
        }
        ColorStops stops = cachedStops;
        index = Math.min(index, stops.count() - 1);
        String hex = gradient ? stops.color(index) : get(key, base);
        Consumer<String> update = s -> {
            String color = s.startsWith("#") ? s : "#" + s;
            if (!color.matches("#[a-fA-F0-9]{6}([a-fA-F0-9]{2})?")) throw new IllegalArgumentException();
            if (gradient) {
                stopsSource = null;
                stops.set(index, stops.position(index), color);
                draft.set(id, "stops", stops.toString());
            } else draft.set(id, key, color);
        };
        if (!rating()) cell(0, "Edit " + NAMES[target], () -> target = (target + 1) % TARGETS.length, null);
        cell(1, mark(id, gradient ? "stops" : key) + hex, () -> edit("Hex color", hex, update),
                () -> draft.set(id, gradient ? "stops" : key, null));
        if (rating()) drawString(mc.fontRenderer, "Text color", left + 4, top + 29, 0xffffff);
        if (target == 0) cycle(2, id, "tint", "", "SOLID", "SOLID", "FIXED", "STRETCHED", "DYNAMIC");
        if (gradient) {
            int at = stops.position(index);
            add(0, 46, 70, "Stop " + (index + 1) + "/" + stops.count(),
                    () -> index = (index + 1) % stops.count(), null);
            add(72, 46, 52, at + "%", () -> edit("Stop 0-100%", Integer.toString(at), s -> {
                int next = Integer.parseInt(s);
                stopsSource = null;
                stops.set(index, next, hex);
                draft.set(id, "stops", stops.toString());
                for (int i = 0; i < stops.count(); i++) if (stops.position(i) == next) index = i;
            }), null);
            if (stops.count() < 101) add(126, 46, 30, "+", () -> {
                stopsSource = null;
                stops.add();
                draft.set(id, "stops", stops.toString());
            }, null);
            if (stops.count() > 2) add(158, 46, 30, "-", () -> {
                stopsSource = null;
                stops.remove(index);
                draft.set(id, "stops", stops.toString());
            }, null);
            boolean stepped = Boolean.parseBoolean(get("stepped", "false"));
            add(190, 46, 118, mark(id, "stepped") + (stepped ? "Stepped" : "Smooth"),
                    () -> draft.set(id, "stepped", Boolean.toString(!stepped)), () -> draft.set(id, "stepped", null));
        }
        if (input != null) return;
        for (int i = 0; i < 15; i++) {
            int rgb = i == 0 ? 0 : i == 1 ? 0xffffff : java.awt.Color.HSBtoRGB((i - 2) / 13F, 0.78F, 1);
            String prefix = hex.length() == 9 ? hex.substring(0, 3) : "#";
            String code = prefix + String.format(Locale.ROOT, "%06X", rgb & 0xffffff);
            GuiButton chip = new GuiButton(300 + i, left + i * 20, top + 70, 20, 20, "") {
                @Override public void drawButton(Minecraft client, int x, int y, float ticks) {
                    super.drawButton(client, x, y, ticks);
                    Gui.drawRect(this.x + 3, this.y + 3, this.x + 17, this.y + 17, 0xff000000 | rgb);
                }
            };
            controls.add(new Control(chip, () -> update.accept(code), null));
        }
        int argb = (int) Long.parseLong(hex.substring(1), 16);
        drawRect(left + 300, top + 70, left + 308, top + 90, argb | 0xff000000);
    }

    private void effects(boolean trail) {
        Entry entry = entries.get(id);
        Reading source = readings.get(id);
        cycle(0, null, "feedback", "FX ", "NORMAL", "NORMAL", "REDUCED", "OFF");
        if (entry == null || source == null) return;
        boolean recommended = source.recommendTrail || bonus() || entry == MeterDrawing.HEALTH;
        if (trail) {
            if (source.range == Reading.Range.NONE) return;
            toggle(1, "trail", "Trail", draft.preview.effects.trailEnabled(id, recommended));
            cycle(2, id, "trailStyle", "", "SHRINK", "SHRINK", "FADE", "BOTH");
            number(3, "holdMs", "Hold ms", 250, 0, Integer.MAX_VALUE);
            number(4, "durationMs", "Run ms", 500, 1, Integer.MAX_VALUE);
            number(5, "trailOpacity", "Opacity %", 80, 0, 100);
            cell(6, "Trail color", () -> { tab = 3; target = 4; }, null);
            if (owner() == Display.BARS && draft.preview.effects.trailEnabled(id, recommended)
                    && draft.preview.effects.preset() != Preset.OFF)
                cell(7, "Preview loss", () -> play(entry, source, null), null);
        } else {
            if (provider()) {
                toggle(1, "marker", "Marker", true);
                number(2, "intensity", "Power %", 100, 0, 100);
                toggle(3, "flash", "Flash", true);
                toggle(4, "pulse", "Pulse", true);
                toggle(5, "fade", "Fade", true);
                if (owner() != Display.BARS || draft.preview.effects.preset()
                        == Preset.OFF
                        || "0".equals(get("intensity", "100"))) return;
                if (Boolean.parseBoolean(get("flash", "true"))) add(0, 69, 66, "Try flash", () -> play(entry, source, Effect.FLASH), null);
                if (Boolean.parseBoolean(get("pulse", "true"))) add(68, 69, 66, "Try pulse", () -> play(entry, source, Effect.PULSE), null);
                if (Boolean.parseBoolean(get("fade", "true"))) add(136, 69, 66, "Try fade", () -> play(entry, source, Effect.FADE), null);
            } else {
                cell(3, "Edit trail", () -> tab = 5, null);
                return;
            }
        }
        if (input == null && owner() == Display.BARS) {
            if (sample != null && (!id.equals(sampleId) || sampleRevision != draft.preview.revision())) {
                sample = null;
            }
            ProviderRow row = sample == null ? null : sample.frame(System.nanoTime() / 1_000_000L);
            Reading value = row == null ? Reading.resource(50, 100) : row.reading;
            ScaledResolution screen = new ScaledResolution(mc);
            Presentation.Spec spec = sampleSize.get(id);
            int x = left + 212;
            MeterDrawing.draw(entry, value, spec, new HudGroups.Box(x, top + 85, 91, 12),
                    screen, row == null ? 1 : row.opacity, row == null ? 0 : row.highlight,
                    row == null ? MeterEffects.Frame.NONE : row.effects);
        }
    }

    private void play(Entry entry, Reading source, Effect effect) {
        sampleId = id;
        sampleRevision = draft.preview.revision();
        sample = new FeedbackSample(draft.preview, entry, source, effect, System.nanoTime() / 1_000_000L);
    }

    private void xpNumber(int x, int width, String key, String title, String suffix, int current, boolean enabled) {
        add(x, 23, width, mark(null, key) + title + " " + current + suffix, () ->
                edit(title + (suffix.equals("%") ? " (75-150)" : " (-12 to 12)"), Integer.toString(current), value -> {
                    int n = Integer.parseInt(value);
                    if (!(suffix.equals("%") ? XpLevel.validSize(n) : XpLevel.validOffset(n)))
                        throw new IllegalArgumentException();
                    draft.set(null, key, Integer.toString(n));
                }), () -> draft.set(null, key, null));
        controls.get(controls.size() - 1).button.enabled = enabled;
    }

    private String fallback(XpLevel.Placement p) {
        String side = name(p.side.name());
        switch (p.obstacle) {
            case OFFHAND: return "Offhand in the way. Using " + side + ".";
            case COOLDOWN: return "Attack indicator in the way. Using " + side + ".";
            case ROWS: return "HUD rows in the way. Using " + side + ".";
            case EDGE: return "Beyond screen edge. Using " + side + ".";
            case SIZE: return "Size unavailable. Using Vanilla.";
            default: return "Neither side fits. Using Vanilla.";
        }
    }

    private void xp(HudGroups.Frame frame, Actions actions) {
        XpLevel xp = draft.preview.xp;
        boolean enabled = xp.position != XpLevel.Position.VANILLA;
        add(0, 0, 140, mark(null, "xp_position") + "Position: " + name(xp.position.name()), () -> {
            XpLevel.Position[] positions = XpLevel.Position.values();
            draft.set(null, "xp_position", positions[(xp.position.ordinal() + 1) % positions.length].name());
        }, () -> draft.set(null, "xp_position", null));
        add(144, 0, 90, "Reset all 3", () -> draft.resetXp(false), null);
        add(238, 0, 70, "Move panel", actions::flip, null);
        xpNumber(0, 100, "xp_text_percent", "Text size", "%", xp.percent, enabled);
        xpNumber(104, 100, "xp_offset_y", "Offset", " px", xp.offset, enabled);
        if (draft.hasPack()) add(208, 23, 100, "Use pack XP", () -> draft.resetXp(true), null);
        else drawCenteredString(mc.fontRenderer, enabled ? "+ moves down" : "Saved values", left + 258, top + 29, 0xaaaaaa);

        ScaledResolution r = new ScaledResolution(mc);
        int w = r.getScaledWidth(), h = r.getScaledHeight(), gui = r.getScaleFactor();
        String level = "100";
        XpLevel.Placement p = XpDrawing.place(draft.preview, frame, w, h, gui, mc.fontRenderer, level);
        boolean hook = mc.ingameGUI instanceof XpDrawing.Installed;
        xpStatus = !hook ? "Preview only. XP hook unavailable in game."
                : !enabled ? "Vanilla keeps the original size and position."
                : p.fallback ? fallback(p)
                : gui == 1 && xp.percent * draft.preview.presentation.get(null).textScale(gui) < 100 ? "GUI scale 1 keeps at least full-size digits."
                : p.side == XpLevel.Position.VANILLA ? "Center is clear. Side settings saved."
                : xp.position == XpLevel.Position.AUTOMATIC ? "Rows cover center. Auto tries right, then left."
                : "Size and offset apply beside the XP bar.";
        if (input != null) return;
        int center = left + 154, strip = top + 69;
        drawRect(left, top + 46, left + 308, top + 93, 0xff252630);
        drawCenteredString(mc.fontRenderer, "Preview", center, top + 49, 0xdddddd);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(ICONS);
        drawTexturedModalRect(center - 91, strip, 0, 64, 182, 5);
        drawTexturedModalRect(center - 91, strip, 0, 69, 93, 5);
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(left * gui, mc.displayHeight - (top + 93) * gui, 308 * gui, 47 * gui);
            XpDrawing.sample(mc.fontRenderer, level, p, center - w / 2, strip - (h - 29));
        } finally {
            GL11.glPopAttrib();
        }
    }

    void draw(HudGroups.Frame frame, String selected, String label, boolean all, boolean mountSample, int percent, int mx, int my, float ticks, Actions actions) {
        id = selected;
        controls.clear();
        for (int i = 0, x = 0; i < TABS.length; i++) {
            int choice = i;
            int width = TAB_WIDTHS[i];
            if (i == tab) {
                drawRect(left + x, top - 22, left + x + width, top, 0xf0151515);
                drawCenteredString(mc.fontRenderer, TABS[i], left + x + width / 2, top - 16, 0xffff55);
            } else add(x, -22, width, TABS[i], () -> { tab = choice; sample = null; }, null);
            x += width + 2;
        }
        if (!layout()) {
            drawRect(left - 4, top - 1, left + 312, top + 135, 0xff151515);
        }
        if (tab == 6) xp(frame, actions);
        else if (!layout()) {
            List<String> rows = new ArrayList<>(readings.keySet());
            rows.removeIf(key -> com.mahghuuuls.justsomebars.core.StatusKey.parse(key) != null
                    && !draft.preview.selections.contains(key));
            if (!shieldAvailable) rows.remove(SHIELD);
            add(0, 0, 104, "Row > " + (id.equals(MeterDrawing.MOUNT.id) ? label : name(label)), () -> {
                actions.select(rows.get((rows.indexOf(id) + 1) % rows.size()));
                sample = null;
                index = 0;
            }, null);
            add(106, 0, 72, all ? "Show all: on" : "Show all: off", actions::show, null);
            add(180, 0, 64, percent >= 0 ? "All " + percent + "%" : (all || mountSample ? "Samples" : "Test all"), actions::level, null);
            add(246, 0, 62, top == 23 ? "Panel v" : "Panel ^", actions::flip, null);
            switch (tab) {
                case 1: display(); break;
                case 2: style(); break;
                case 3: colors(); break;
                case 4: effects(false); break;
                case 5: effects(true); break;
                default: break;
            }
        }
        for (Control control : controls) control.button.drawButton(mc, mx, my, ticks);
        if (input != null) {
            drawRect(left, top + 67, left + 308, top + 92, 0xff151515);
            input.drawTextBox();
        }
    }
}

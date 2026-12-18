package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.client.editor.LayoutScreen;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Definition;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Value;
import com.mahghuuuls.justsomebars.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.util.*;

/** A definition is one draggable block. Its active marks each receive a separate line and meter. */
public final class StatusDrawing {
    private final List<Block> blocks = new ArrayList<>();
    private final Map<String, MeterEffects.Clock> trails = new HashMap<>();
    private SurvivalLayout previous;
    private int revision;
    private Object session;

    public void reset(Object token) {
        blocks.clear();
        if (token != session) {
            session = token;
            trails.clear();
            previous = null;
        }
    }

    public void place(StatusBoard board, SurvivalLayout layout, HudGroups.Frame frame, ScaledResolution screen,
                      LayoutScreen editor, HudTrace trace) {
        if (previous != layout || revision != layout.revision()) {
            trails.clear();
            previous = layout;
            revision = layout.revision();
        }
        trails.keySet().retainAll(board.rows().keySet());
        for (String id : layout.selections) {
            Definition def = board.definitions().get(id);
            List<Value> live = board.rows().get(id);
            List<Value> values = editor != null && def != null ? editor.statusPreview(def, live) : live;
            boolean sample = values != live;
            boolean hideFull = def != null && layout.policy(def.entry).hideFull;
            Display owner = layout.owner(id, Display.BARS);
            if (trace != null) {
                StatusBoard.State state = board.state(StatusKey.parse(id));
                Reading r = values == null ? null : values.get(0).reading;
                HudTrace.Reason reason = board.failed(id) ? HudTrace.Reason.DRAW_FAILED
                        : state == StatusBoard.State.PENDING ? HudTrace.Reason.PENDING
                        : state == StatusBoard.State.UNAVAILABLE ? HudTrace.Reason.UNAVAILABLE
                        : owner == Display.ORIGINAL ? HudTrace.Reason.ORIGINAL
                        : sample ? HudTrace.Reason.SAMPLE
                        : state == StatusBoard.State.ABSENT ? HudTrace.Reason.ABSENT
                        : values == null ? HudTrace.Reason.NOT_GRANTED
                        : owner == Display.HIDDEN ? HudTrace.Reason.HIDDEN : HudTrace.Reason.UNKNOWN;
                trace.record(id, "statusworks", r != null ? r : state == StatusBoard.State.PENDING
                        ? Reading.PENDING : Reading.ABSENT, values == null ? Display.ORIGINAL : owner,
                        hideFull ? HudTrace.Rule.HIDE_FULL : HudTrace.Rule.AVAILABLE, reason);
                trace.rows.get(id).requested = owner;
            }
            if (def == null) continue;
            try {
                if (editor != null) {
                    Reading value = values == null ? null : values.get(0).reading;
                    editor.describe(def.entry, value == null ? Reading.ABSENT : value);
                }
                if (owner != Display.BARS) continue;
                if (values == null || values.isEmpty()) continue;
                Block block = new Block(def, layout.presentation.get(id));
                for (Value value : values) {
                    Reading r = value.reading;
                    if (hideFull && !sample && r != null && r.range == Reading.Range.MAXIMUM && r.value >= r.high) {
                        if (layout.reserves(id, false)) block.add(value, screen, editor, null);
                        if (trace != null) trace.result(id, HudTrace.Reason.FULL);
                        continue;
                    }
                    MeterEffects.Frame effect = MeterEffects.Frame.NONE;
                    if (r != null && def.key.kind == StatusKey.Kind.POOL && editor == null) {
                        effect = trails.computeIfAbsent(id, k -> layout.effects.new Clock(k)).sample(session, r,
                                MeterPlan.resolve(def.entry, r, block.spec) != Entry.Mode.VALUE, false,
                                System.nanoTime() / 1_000_000L);
                    }
                    block.add(value, screen, editor, effect);
                }
                if (block.height > 0) {
                    frame.add(id, def.entry.side, def.entry.order, block.width, block.height, block.spec.gap);
                    frame.overflow(id, block.aboveRows, block.lowest - block.height, 0);
                    blocks.add(block);
                }
            } catch (RuntimeException | LinkageError error) {
                board.fail(id, error);
            }
        }
    }

    public void draw(StatusBoard board, HudGroups.Frame frame, ScaledResolution screen, HudTrace trace) {
        for (Block block : blocks) {
            String id = block.def.key.key;
            try {
                HudGroups.Box box = frame.box(id);
                if (box == null || block.lines.isEmpty()) continue;
                block.draw(box, screen);
                if (trace != null && trace.rows.containsKey(id) && trace.rows.get(id).reason != HudTrace.Reason.SAMPLE) trace.drawn(id);
            } catch (RuntimeException | LinkageError failure) {
                board.fail(id, failure);
            }
        }
        blocks.clear();
    }

    static int rowHeight(int height, int icon, int text, boolean above) {
        int body = Math.max(height, icon);
        return above ? body + text : Math.max(body, text);
    }

    private static final class Block {
        final Definition def;
        final Presentation.Spec spec;
        final List<Line> lines = new ArrayList<>();
        int width, height, aboveRows, lowest;
        final MeterDrawing.ItemIcon itemIcon;
        final Item item;

        Block(Definition def, Presentation.Spec spec) {
            this.def = def;
            this.spec = spec;
            item = def.item == null || def.entry.icon != null ? null
                    : Item.REGISTRY.getObject(new ResourceLocation(def.item));
            itemIcon = item == null || item == net.minecraft.init.Items.AIR ? null : this::item;
        }

        void add(Value value, ScaledResolution screen, LayoutScreen editor, MeterEffects.Frame effect) {
            Minecraft mc = Minecraft.getMinecraft();
            int half = screen.getScaledWidth() / 2;
            MeterPlan plan = value.reading == null ? null : MeterDrawing.measure(def.entry, value.reading,
                    spec, screen.getScaleFactor(), half, itemIcon != null);
            if (editor != null && plan != null) editor.record(def.entry, plan);
            boolean art = itemIcon != null || def.entry.icon != null;
            int icon = spec.icon && art ? spec.iconSize : 0;
            int outer = plan == null ? spec.width + (icon > 0 ? icon + 2 : 0) : plan.outerWidth;
            boolean above = plan != null && spec.textAbove;
            boolean side = plan != null && !above && (!art || def.key.kind == StatusKey.Kind.MARK
                    || value.needsLabel);
            String label = side ? value.compact : above || plan == null ? value.caption : "";
            int budget = side ? Math.max(30, half - outer - 5) : spec.width;
            List<String> labels = label.isEmpty() ? Collections.emptyList()
                    : mc.fontRenderer.listFormattedStringToWidth(label, budget);
            int sideWidth = 0;
            if (side) for (String part : labels) sideWidth = Math.max(sideWidth, mc.fontRenderer.getStringWidth(part) + 3);
            int textHeight = labels.size() * 10;
            int lineHeight = rowHeight(spec.height, icon, textHeight, above);
            width = Math.max(width, outer + sideWidth);
            if (height > 0) height += spec.gap;
            if (plan != null) {
                int body = spec.textAbove ? Math.max(spec.height, icon) : lineHeight;
                int bottom = height + lineHeight - (body - spec.height) / 2;
                aboveRows = Math.max(aboveRows, spec.height + plan.above() - bottom);
                lowest = Math.max(lowest, bottom + plan.below());
            }
            if (effect != null) lines.add(new Line(value, height, lineHeight, outer, effect, icon, labels));
            height += lineHeight;
        }

        void draw(HudGroups.Box box, ScaledResolution screen) {
            Minecraft mc = Minecraft.getMinecraft();
            boolean left = def.entry.side == Entry.Side.LEFT;
            int center = box.edge(def.entry.side);
            for (Line line : lines) {
                int bottom = box.bottom - height + line.offset + line.height;
                int top = bottom - line.height;
                int icon = line.icon;
                boolean indicator = line.value.reading == null;
                boolean side = !indicator && !spec.textAbove;
                int outer = left ? center - line.outer : center + line.outer;
                if (indicator || !line.labels.isEmpty()) HudDrawing.withState(() -> {
                    if (indicator && icon > 0) {
                        int x = left ? outer : outer - icon;
                        MeterDrawing.centeredIcon(line.height, icon, screen.getScaleFactor(), () -> {
                            if (itemIcon != null) itemIcon.draw(x, top, icon);
                            else {
                                GlStateManager.color(1, 1, 1, 1);
                                mc.getTextureManager().bindTexture(new ResourceLocation(def.entry.icon));
                                net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 0, icon, icon, icon, icon);
                            }
                        });
                    }
                    int y = top + (side || indicator ? (line.height - line.labels.size() * 10) / 2 : 0);
                    for (String part : line.labels) {
                        int x = left ? center - spec.width : center;
                        if (side) x = left ? outer - 3 - mc.fontRenderer.getStringWidth(part) : outer + 3;
                        mc.fontRenderer.drawStringWithShadow(part, x, y, 0xffffff);
                        y += 10;
                    }
                });
                if (!indicator) {
                    int body = side ? line.height : Math.max(spec.height, icon);
                    bottom -= (body - spec.height) / 2;
                    MeterDrawing.draw(def.entry, line.value.reading, spec,
                            new HudGroups.Box(box.left, bottom, width, spec.height),
                            screen, 1, 0, line.effect, itemIcon);
                }
            }
        }

        void item(int x, int y, int size) {
            Minecraft mc = Minecraft.getMinecraft();
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(x, y, 0);
                GlStateManager.scale(size / 16F, size / 16F, 1);
                RenderHelper.enableGUIStandardItemLighting();
                mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(item, 1, def.meta), 0, 0);
            } finally {
                RenderHelper.disableStandardItemLighting();
                GlStateManager.popMatrix();
            }
        }
    }

    private static final class Line {
        final Value value;
        final int offset, height, outer, icon;
        final List<String> labels;
        final MeterEffects.Frame effect;

        Line(Value value, int offset, int height, int outer, MeterEffects.Frame effect, int icon, List<String> labels) {
            this.outer = outer;
            this.icon = icon;
            this.labels = labels;
            this.value = value;
            this.offset = offset;
            this.height = height;
            this.effect = effect;
        }
    }
}

package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.api.v1.Entry.Side;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.MeterEffects.Frame;
import com.mahghuuuls.justsomebars.core.LabelFormat;
import com.mahghuuuls.justsomebars.core.Presentation.Spec;
import com.mahghuuuls.justsomebars.core.StyleBook;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import com.mahghuuuls.justsomebars.core.HudGroups.Box;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;

/** Built-ins and providers share the exact measurement and draw path. */
public final class MeterDrawing {
    private static final String ICONS = "minecraft:textures/gui/icons.png";
    public static final Entry HEALTH = new Entry("justsomebars:health", "Health", ICONS,
            EnumSet.allOf(Mode.class), Mode.INSIDE, Side.LEFT, 0, 0xff3840, 10);
    public static final Entry BONUS = new Entry("justsomebars:absorption", "Absorption", ICONS,
            EnumSet.of(Mode.INSIDE), Mode.INSIDE, Side.LEFT, 0, 0xffc72a, 0);
    private static final Entry BADGE = new Entry(BONUS.id, BONUS.label, ICONS,
            EnumSet.of(Mode.VALUE), Mode.VALUE, Side.LEFT, 0, BONUS.rgb, 0);
    public static final Entry MOUNT = new Entry(com.mahghuuuls.justsomebars.core.SurvivalLayout.MOUNT,
            "Mount Health", "justsomebars:textures/gui/hud/icons/mount_health.png",
            EnumSet.allOf(Mode.class), Mode.INSIDE, Side.RIGHT, 0, 0xe45b46, 10);
    public static final Entry FOOD = new Entry("justsomebars:hunger", "Hunger", ICONS,
            EnumSet.allOf(Mode.class), Mode.BAR, Side.RIGHT, 0, 0xee9735, 10);
    public static final Entry AIR = new Entry("justsomebars:air", "Air", ICONS,
            EnumSet.allOf(Mode.class), Mode.BAR, Side.RIGHT, 30, 0x59d6f4, 10);

    // Do not retain the key, player or world in cached values.
    private static final Map<Entry, Cache> CACHE = new WeakHashMap<>();

    private MeterDrawing() {}

    private static StyleTextures textures;

    public static void reload(StyleBook styles, IResourceManager manager) {
        CACHE.clear();
        if (textures != null) textures.release();
        textures = new StyleTextures(styles, manager);
    }

    public static String effective(Kind kind, String entry) {
        return textures.resolver.effective(kind, entry, textures.preferences());
    }

    private static final class Cache {
        final ResourceLocation icon;
        MeterPlan plan;
        Spec spec;
        Reading last;
        int guiScale, space;
        boolean unicode, itemIcon;
        FontRenderer font;

        Cache(Entry entry) {
            icon = entry.icon == null ? null : new ResourceLocation(entry.icon);
        }

        MeterPlan measure(Entry entry, Reading r, Spec settings, int scale, int available, FontRenderer renderer, boolean item) {
            if (plan != null && itemIcon == item && settings == spec && guiScale == scale && space == available
                    && font == renderer && unicode == renderer.getUnicodeFlag() && last.range == r.range
                    && last.value == r.value && last.low == r.low && last.high == r.high) return plan;
            plan = new MeterPlan(entry, r, settings, scale, available, renderer.FONT_HEIGHT, renderer::getStringWidth,
                    entry == BONUS || entry == BADGE, item || entry.icon != null);
            itemIcon = item;
            last = r;
            spec = settings;
            guiScale = scale;
            space = available;
            font = renderer;
            unicode = renderer.getUnicodeFlag();
            return plan;
        }
    }

    public static int background(Entry entry) {
        return entry == HEALTH || entry == MOUNT ? 0xff401e23 : entry == FOOD ? 0xff402616
                : entry == AIR ? 0xff133249 : 0xff192135;
    }

    public static MeterPlan measure(Entry entry, Reading r, Spec settings, int scale, int space) {
        return measure(entry, r, settings, scale, space, false);
    }

    static MeterPlan measure(Entry entry, Reading r, Spec settings, int scale, int space, boolean item) {
        return CACHE.computeIfAbsent(entry, Cache::new).measure(entry, r, settings, scale, space,
                Minecraft.getMinecraft().fontRenderer, item);
    }

    public static void draw(Entry entry, Reading reading, Spec spec, Box box, ScaledResolution screen,
                            float opacity, float highlight) {
        draw(entry, reading, spec, box, screen, opacity, highlight, Frame.NONE);
    }

    public static void draw(Entry entry, Reading reading, Spec spec, Box box, ScaledResolution screen,
                            float opacity, float highlight, Frame effects) {
        draw(entry, reading, spec, box, screen, opacity, highlight, effects, null);
    }

    static int iconInsetPixels(int height, int iconSize, int scale) {
        // A taller Statusworks icon defines the row bounds. Match its whole-GUI-unit bar inset.
        if (iconSize > height) return Math.floorDiv(height - iconSize, 2) * scale;
        return ((height - iconSize) * scale + 1) / 2;
    }

    /** Draw at the row top, translating just the icon by an integral number of screen pixels. */
    static void centeredIcon(int height, int size, int scale, Runnable draw) {
        int inset = iconInsetPixels(height, size, scale);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, inset / (float) scale, 0);
            draw.run();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    interface ItemIcon { void draw(int x, int y, int size); }

    static void draw(Entry entry, Reading reading, Spec spec, Box box, ScaledResolution screen,
                     float opacity, float highlight, Frame effects, ItemIcon item) {
        Minecraft mc = Minecraft.getMinecraft();
        int scale = screen.getScaleFactor();
        int center = box.edge(entry.side);
        int bottom = box.bottom;
        MeterPlan plan = measure(entry, reading, spec, scale, screen.getScaledWidth() / 2, item != null);
        boolean left = entry.side == Side.LEFT;
        int x = left ? center - plan.width : center;
        int top = bottom - plan.height;
        int edge = left ? center - plan.outerWidth : center + plan.outerWidth;
        HudDrawing.withState(() -> {
            if (plan.iconSize > 0) {
                GlStateManager.color(1, 1, 1, opacity);
                int iconX = left ? edge : edge - plan.iconSize;
                centeredIcon(plan.height, plan.iconSize, scale, () -> {
                    if (item != null) item.draw(iconX, top, plan.iconSize);
                    else {
                        mc.getTextureManager().bindTexture(CACHE.get(entry).icon);
                        drawIcon(entry, iconX, top, plan.iconSize);
                    }
                });
            }
            if (plan.mode != Mode.VALUE) {
                int background = background(entry);
                BarRenderer.draw(x, top, plan, entry, LabelFormat.fraction(reading), background, opacity,
                        effects, textures);
            }
            if (highlight > 0) {
                int alpha = Math.round(highlight * 170);
                Gui.drawRect(x, top, x + plan.width, bottom, (alpha << 24) | 0xff3535);
            }
            if (plan.text.isEmpty()) return;
            int labelX = plan.labelX(center, left);
            HudDrawing.drawValue(mc.fontRenderer, plan.text, labelX, top, plan.labelWidth, plan.height,
                    scale, plan.rawWidth, opacity, plan.scale, textures.preferences().colors(entry.id).text);
        });
    }

    public static MeterPlan badge(MeterPlan health, Reading bonus, Spec spec, int space, int scale) {
        return measure(BADGE, bonus, spec, scale, Math.max(0, space - health.outerWidth - 3));
    }

    public static void beside(MeterPlan health, MeterPlan badge, int center, int bottom, int scale) {
        int edge = center - health.outerWidth - 3;
        int y = bottom - (health.height + badge.labelHeight) / 2;
        Minecraft mc = Minecraft.getMinecraft();
        HudDrawing.withState(() -> {
            int left = edge - badge.labelWidth;
            if (badge.iconSize > 0) {
                mc.getTextureManager().bindTexture(CACHE.get(BADGE).icon);
                centeredIcon(health.height, badge.iconSize, scale, () ->
                        drawIcon(BADGE, left - badge.iconSize - 2, bottom - health.height, badge.iconSize));
            }
            HudDrawing.drawValue(mc.fontRenderer, badge.text, left, y, badge.labelWidth, badge.labelHeight,
                    scale, badge.rawWidth, 1, badge.scale, textures.preferences().colors(BONUS.id).text);
        });
    }

    public static void strip(MeterPlan health, Reading bonus, Frame effects, int center, int bottom) {
        int x = center - health.width + 2;
        int width = health.width - 4;
        int fill = (int) Math.round(width * LabelFormat.fraction(bonus));
        int y = bottom - health.height + 1;
        HudDrawing.withState(() -> {
            if (fill > 0) BarRenderer.fill(x, y, width, 2, fill, LabelFormat.fraction(bonus), BONUS, 1, textures);
            BarRenderer.trail(x, y, width, 2, fill, effects, 1);
        });
    }

    private static void drawIcon(Entry entry, int x, int y, int size) {
        boolean gold = entry == BONUS || entry == BADGE;
        if (gold || entry == HEALTH || entry == FOOD || entry == AIR) {
            int v = gold || entry == HEALTH ? 0 : entry == FOOD ? 27 : 18;
            Gui.drawScaledCustomSizeModalRect(x, y, 16, v, 9, 9, size, size, 256, 256);
            if (entry != AIR) Gui.drawScaledCustomSizeModalRect(x, y, gold ? 160 : 52, v, 9, 9, size, size, 256, 256);
        } else {
            Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, 9, 9, size, size, 9, 9);
        }
    }
}

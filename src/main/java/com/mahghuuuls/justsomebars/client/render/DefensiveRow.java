package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.RatingSlot;
import com.mahghuuuls.justsomebars.core.HudGroups;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

import java.util.EnumSet;

public final class DefensiveRow {
    private final Cell armor = new Cell("armor", "minecraft:textures/gui/icons.png");
    private final Cell toughness = new Cell("toughness", Tags.MOD_ID + ":textures/gui/hud/icons/toughness.png");
    private final Cell shield = new Cell("magic_shielding", Tags.MOD_ID + ":textures/gui/hud/icons/magic_shielding.png");
    private final Presentation presentation;

    public DefensiveRow(Presentation presentation) {
        this.presentation = presentation;
    }

    public void clear() {
        armor.clear();
        toughness.clear();
        shield.clear();
    }

    public void measure(DefenseFrame ratings, int scale, HudGroups.Frame frame) {
        armor.measure(ratings.armor, ratings.fixedArmor, scale);
        toughness.measure(ratings.toughness, ratings.fixedToughness, scale);
        shield.measure(ratings.shielding, ratings.fixedShield, scale);
        armor.place(frame, -30);
        toughness.place(frame, -29);
        shield.place(frame, -28);
    }

    public void draw(HudGroups.Frame frame, int scale) {
        HudDrawing.withState(() -> {
            armor.draw(frame, scale);
            toughness.draw(frame, scale);
            shield.draw(frame, scale);
        });
    }

    private final class Cell {
        final Entry entry;
        final ResourceLocation texture;
        final RatingSlot slot = new RatingSlot();
        MeterPlan plan;
        Presentation.Spec last;
        int guiScale, minimum;

        Cell(String id, String icon) {
            entry = new Entry(Tags.MOD_ID + ":" + id, id, icon, EnumSet.of(Entry.Mode.VALUE),
                    Entry.Mode.VALUE, Entry.Side.LEFT, 0, 0, 0);
            texture = new ResourceLocation(icon);
        }

        void clear() {
            last = null;
            plan = null;
            slot.clear();
        }

        void measure(Double value, boolean fixed, int scale) {
            Presentation.Spec spec = presentation.get(entry.id);
            if (spec != last || guiScale != scale) {
                clear();
                last = spec;
                guiScale = scale;
                minimum = MeterPlan.extent(Minecraft.getMinecraft().fontRenderer.getStringWidth("00") - 1,
                        spec.textScale(scale), scale);
            }
            plan = value == null ? null : MeterDrawing.measure(entry, Reading.number(value), spec, scale, 91);
            slot.measure(fixed, plan, spec, minimum, scale, Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT);
        }

        void place(HudGroups.Frame frame, int order) {
            frame.rating(entry.id, order, slot.width(), slot.step() - last.gap, last.gap);
        }

        void draw(HudGroups.Frame frame, int scale) {
            HudGroups.Box box = frame.box(entry.id);
            if (plan == null || box == null) return;
            int x = box.left;
            int bottom = box.bottom;
            Minecraft mc = Minecraft.getMinecraft();
            int size = plan.iconSize;
            int height = box.height;
            if (size > 0) {
                GlStateManager.color(1, 1, 1, 1);
                mc.getTextureManager().bindTexture(texture);
                boolean atlas = this == armor;
                MeterDrawing.centeredIcon(height, size, scale, () ->
                        Gui.drawScaledCustomSizeModalRect(box.left, bottom - height,
                                atlas ? 34 : 0, atlas ? 9 : 0, 9, 9, size, size, atlas ? 256 : 9, atlas ? 256 : 9));
                x += size + 1;
            }
            HudDrawing.drawValue(mc.fontRenderer, plan.text, x, bottom - height, plan.labelWidth, height,
                    scale, plan.rawWidth, 1, plan.scale,
                    com.mahghuuuls.justsomebars.client.ClientSetup.currentLayout().styles.colors(entry.id).text);
        }
    }
}

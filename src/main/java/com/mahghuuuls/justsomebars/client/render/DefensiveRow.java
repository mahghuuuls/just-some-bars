package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.RatingSlot;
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

    public int measure(DefenseFrame ratings, int scale) {
        armor.measure(ratings.armor, ratings.fixedArmor, scale);
        toughness.measure(ratings.toughness, ratings.fixedToughness, scale);
        shield.measure(ratings.shielding, ratings.fixedShield, scale);
        return Math.max(armor.slot.step(), Math.max(toughness.slot.step(), shield.slot.step()));
    }

    public void draw(int left, int bottom, int scale) {
        HudDrawing.withState(() -> {
            armor.draw(left, bottom, scale);
            toughness.draw(left + armor.slot.width(), bottom, scale);
            shield.draw(left + armor.slot.width() + toughness.slot.width(), bottom, scale);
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

        void draw(int x, int bottom, int scale) {
            if (plan == null) return;
            Minecraft mc = Minecraft.getMinecraft();
            int size = plan.iconSize;
            int height = Math.max(size, plan.labelHeight);
            if (size > 0) {
                GlStateManager.color(1, 1, 1, 1);
                mc.getTextureManager().bindTexture(texture);
                boolean atlas = this == armor;
                Gui.drawScaledCustomSizeModalRect(x, bottom - height + (height - size) / 2,
                        atlas ? 34 : 0, atlas ? 9 : 0, 9, 9, size, size, atlas ? 256 : 9, atlas ? 256 : 9);
                x += size + 1;
            }
            HudDrawing.drawValue(mc.fontRenderer, plan.text, x, bottom - height, plan.labelWidth, height,
                    scale, plan.rawWidth, 1, plan.scale);
        }
    }
}

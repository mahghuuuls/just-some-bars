package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.PlanFixture;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import org.junit.jupiter.api.Test;

import static net.minecraft.entity.SharedMonsterAttributes.ARMOR;
import static net.minecraft.entity.SharedMonsterAttributes.ARMOR_TOUGHNESS;
import static org.junit.jupiter.api.Assertions.*;

class DefensiveRatingsTest {
    private final DefensiveRatings reader = new DefensiveRatings();
    private final AttributeMap attributes = new AttributeMap();

    @Test void separatesMissingFromZero() {
        assertTrue(reader.read(attributes, true, true).isEmpty());
        attributes.registerAttribute(ARMOR_TOUGHNESS);
        DefenseFrame onlyToughness = reader.read(attributes, true, true);
        assertFalse(onlyToughness.isEmpty());
        assertNull(onlyToughness.armor);
        assertEquals(0.0, onlyToughness.toughness);
        assertTrue(reader.read(attributes, false, false).isEmpty());
    }

    @Test void hidesZerosIndependentlyAndRestoresPositiveValues() {
        IAttributeInstance armor = attributes.registerAttribute(ARMOR);
        IAttributeInstance toughness = attributes.registerAttribute(ARMOR_TOUGHNESS);
        double[][] steps = {{16, 8}, {6, 0}, {0, 4}, {0, 0}, {16, 8}, {0, 0.004}};
        for (double[] step : steps) {
            armor.setBaseValue(step[0]);
            toughness.setBaseValue(step[1]);
            DefenseFrame raw = reader.read(attributes, true, true);
            DefenseFrame visible = raw.visible(false, false);
            assertEquals(step[0], raw.armor);
            assertEquals(step[1], raw.toughness);
            assertEquals(step[0] > 0 ? raw.armor : null, visible.armor);
            assertEquals(step[1] > 0 ? raw.toughness : null, visible.toughness);
            assertEquals(step[0] == 0 && step[1] == 0, visible.isEmpty());
        }
    }

    @Test void alwaysShowIsIndependentAndCannotInventAnAbsentRating() {
        DefenseFrame zero = new DefenseFrame(0.0, 0.0);
        assertEquals(0.0, zero.visible(true, false).armor);
        assertNull(zero.visible(true, false).toughness);
        assertNull(zero.visible(false, true).armor);
        assertEquals(0.0, zero.visible(false, true).toughness);
        assertTrue(DefenseFrame.EMPTY.visible(true, true).isEmpty());
    }

    @Test void usesEffectiveValuesAndKeepsSnapshotsIndependent() {
        IAttributeInstance toughness = attributes.registerAttribute(ARMOR_TOUGHNESS);
        toughness.setBaseValue(4);
        attributes.registerAttribute(ARMOR).setBaseValue(16);
        AttributeModifier bonus = new AttributeModifier("bonus", 2, 0);
        assertEquals(4.0, reader.read(attributes, true, true).toughness);
        toughness.applyModifier(bonus);
        DefenseFrame equipped = reader.read(attributes, true, true);
        toughness.removeModifier(bonus);
        assertEquals(16.0, equipped.armor);
        assertEquals(6.0, equipped.toughness);
        assertEquals(4.0, reader.read(attributes, true, true).toughness);
    }

    @Test void preservesHighAndFractionalRatings() {
        attributes.registerAttribute(ARMOR).setBaseValue(30);
        attributes.registerAttribute(ARMOR_TOUGHNESS).setBaseValue(0.004);
        DefenseFrame values = reader.read(attributes, true, true);
        assertEquals("30", PlanFixture.measure(Reading.number(values.armor)).text);
        assertEquals(0.004, values.toughness);
        assertEquals("0.004", PlanFixture.measure(Reading.number(values.toughness)).text);
    }

    @Test void oneFaultCannotDisableTheOtherRatingOrInventAnArmorValue() {
        AttributeMap broken = new AttributeMap() {
            @Override public ModifiableAttributeInstance getAttributeInstance(IAttribute attribute) {
                if (attribute == ARMOR_TOUGHNESS) throw new IllegalStateException("test fault");
                return super.getAttributeInstance(attribute);
            }
        };
        broken.registerAttribute(ARMOR).setBaseValue(8);
        DefenseFrame values = reader.read(broken, true, true);
        assertEquals(8.0, values.armor);
        assertNull(values.toughness);
        assertTrue(reader.read(broken, false, true).isEmpty());
        attributes.registerAttribute(ARMOR_TOUGHNESS).setBaseValue(2);
        assertEquals(2.0, reader.read(attributes, true, true).toughness);
    }
}

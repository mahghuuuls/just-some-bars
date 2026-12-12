package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.core.DefenseFrame;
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
        assertEquals("30", DefenseFrame.label(values.armor));
        assertEquals(0.004, values.toughness);
        assertEquals("0.004", DefenseFrame.label(values.toughness));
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

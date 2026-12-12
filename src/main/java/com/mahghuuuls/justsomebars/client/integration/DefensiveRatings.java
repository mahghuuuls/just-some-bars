package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.core.DefenseFrame;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import org.apache.logging.log4j.LogManager;

public final class DefensiveRatings {
    private final Reader armor = new Reader(SharedMonsterAttributes.ARMOR);
    private final Reader toughness = new Reader(SharedMonsterAttributes.ARMOR_TOUGHNESS);

    public DefenseFrame read(AbstractAttributeMap attributes, boolean showArmor, boolean showToughness) {
        return new DefenseFrame(showArmor ? armor.read(attributes) : null,
                showToughness ? toughness.read(attributes) : null);
    }

    private static final class Reader {
        private final IAttribute attribute;
        private boolean reported;

        private Reader(IAttribute attribute) {
            this.attribute = attribute;
        }

        private Double read(AbstractAttributeMap attributes) {
            try {
                IAttributeInstance instance = attributes.getAttributeInstance(attribute);
                if (instance == null) return null;
                double effective = instance.getAttributeValue();
                return Double.isFinite(effective) ? effective : null;
            } catch (RuntimeException failure) {
                if (!reported) {
                    reported = true;
                    LogManager.getLogger("justsomebars").warn("Cannot read " + attribute.getName(), failure);
                }
                return null;
            }
        }
    }
}

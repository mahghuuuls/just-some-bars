package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.core.DefenseFrame;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import org.apache.logging.log4j.LogManager;

import java.util.function.Function;

public final class DefensiveRatings {
    private final Reader armor = new Reader(SharedMonsterAttributes.ARMOR);
    private final Reader toughness = new Reader(SharedMonsterAttributes.ARMOR_TOUGHNESS);
    private final Reader shield = new Reader("potioncore.magicShielding");

    public DefenseFrame read(AbstractAttributeMap attributes, boolean showArmor, boolean showToughness) {
        return read(attributes, showArmor, showToughness, false);
    }

    public DefenseFrame read(AbstractAttributeMap attributes, boolean showArmor, boolean showToughness, boolean showShield) {
        return new DefenseFrame(showArmor ? armor.read(attributes) : null,
                showToughness ? toughness.read(attributes) : null,
                showShield ? shield.read(attributes) : null);
    }

    private static final class Reader {
        private final String name;
        private final Function<AbstractAttributeMap, IAttributeInstance> lookup;
        private boolean reported;

        private Reader(IAttribute attribute) {
            name = attribute.getName();
            lookup = map -> map.getAttributeInstance(attribute);
        }

        private Reader(String name) {
            this.name = name;
            lookup = map -> map.getAttributeInstanceByName(name);
        }

        private Double read(AbstractAttributeMap attributes) {
            try {
                IAttributeInstance instance = lookup.apply(attributes);
                if (instance != null) {
                    double effective = instance.getAttributeValue();
                    if (Double.isFinite(effective)) return effective;
                }
                if (!reported) {
                    reported = true;
                    LogManager.getLogger("justsomebars").warn("Missing or invalid attribute " + name);
                }
                return null;
            } catch (RuntimeException failure) {
                if (!reported) {
                    reported = true;
                    LogManager.getLogger("justsomebars").warn("Cannot read " + name, failure);
                }
                return null;
            }
        }
    }
}

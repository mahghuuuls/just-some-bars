package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.DefenseOwnership;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.Test;

import static com.mahghuuuls.justsomebars.core.DefenseOwnership.Shield.*;
import static com.mahghuuuls.justsomebars.core.DefenseOwnership.resolve;
import static org.junit.jupiter.api.Assertions.*;

class ShieldingTest {
    @Test void failedSampleReleasesTheShieldButPreservesIndependentToughness() {
        DefenseFrame raw = new DefenseFrame(30.0, 8.0, null);
        for (boolean replace : new boolean[] {false, true}) {
            DefenseOwnership choice = resolve(replace, true, BARS, true, true, false);
            assertFalse(choice.replaceArmor || choice.drawShield || choice.suppressShield);
            assertTrue(choice.suppressToughness);
            assertEquals(8, choice.project(raw).toughness);
            assertNull(choice.project(raw).armor);
            assertNull(choice.project(raw).shielding);
        }
        assertTrue(resolve(true, true, BARS, true, false, false).project(raw).isEmpty());
        assertEquals(8, resolve(true, true, INHERIT, false, false, false).project(raw).toughness);
    }

    @Test void replacingToughnessFiltersOnlyItsNativeSample() {
        AttributeMap map = new AttributeMap();
        IAttributeInstance toughness = map.registerAttribute(net.minecraft.entity.SharedMonsterAttributes.ARMOR_TOUGHNESS);
        toughness.setBaseValue(8);
        try {
            PotionCoreOverlay.begin(resolve(false, true, INHERIT, true, true));
            assertEquals(0, PotionCoreOverlay.sample(toughness));
            assertEquals(8, toughness.getAttributeValue());
            assertFalse(PotionCoreOverlay.hasNativeDecoration());
            PotionCoreOverlay.begin(resolve(false, false, INHERIT, true, true));
            assertEquals(8, PotionCoreOverlay.sample(toughness));
            assertTrue(PotionCoreOverlay.hasNativeDecoration());
        } finally {
            PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
        }
    }

    @Test void compatibleUnknownVersionWarnsAtInitializationAndKeepsTheHook() {
        java.util.List<String> warnings = new java.util.ArrayList<>();
        PotionCoreOverlay bridge = new PotionCoreOverlay("1.10-test", true, warnings::add);
        for (int session = 0; session < 2; session++) {
            assertTrue(resolve(true, false, INHERIT, bridge.present, bridge.verified).drawShield);
        }
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("Potion Core") && warnings.get(0).contains("1.10-test"));
        PotionCoreOverlay failed = new PotionCoreOverlay("1.10-test", false, warnings::add);
        assertSame(DefenseOwnership.NATIVE, resolve(true, true, INHERIT, failed.present, failed.verified));
        warnings.clear();
        assertFalse(new PotionCoreOverlay(null, false, warnings::add).present);
        assertTrue(new PotionCoreOverlay("1.9_for_1.12.2", true, warnings::add).verified);
        assertTrue(warnings.isEmpty());
        assertFalse(new PotionCoreOverlay("1.9_for_1.12.2", false, warnings::add).verified);
        assertEquals(1, warnings.size());
    }

    @Test void filtersOnlyTheNativeOverlaySample() {
        AttributeMap map = new AttributeMap();
        IAttributeInstance resistance = map.registerAttribute(new RangedAttribute(null,
                "potioncore.damageResistance", 1, 0, 2));
        IAttributeInstance shield = map.registerAttribute(new RangedAttribute(null,
                "potioncore.magicShielding", 0, 0, 100));
        resistance.setBaseValue(1.5);
        shield.setBaseValue(6);
        try {
            PotionCoreOverlay.begin(resolve(true, false, INHERIT, true, true));
            assertEquals(1, PotionCoreOverlay.sample(resistance));
            assertEquals(0, PotionCoreOverlay.sample(shield));
            assertFalse(PotionCoreOverlay.hasNativeDecoration());
            assertEquals(1.5, resistance.getAttributeValue());
            assertEquals(6, shield.getAttributeValue());
            PotionCoreOverlay.begin(resolve(false, false, BARS, true, true));
            assertEquals(0, PotionCoreOverlay.sample(shield));
            assertFalse(PotionCoreOverlay.hasNativeDecoration());
            assertEquals(1.5, PotionCoreOverlay.sample(resistance));
            assertTrue(PotionCoreOverlay.hasNativeDecoration());
            PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
            assertFalse(PotionCoreOverlay.hasNativeDecoration());
            assertEquals(6, PotionCoreOverlay.sample(shield));
        } finally {
            PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
        }
    }

    @Test void shieldIsAnIndependentPointValue() {
        DefensiveRatings reader = new DefensiveRatings();
        AttributeMap map = new AttributeMap();
        assertNull(reader.read(map, false, false, true).shielding);
        IAttributeInstance slot = map.registerAttribute(new RangedAttribute(null,
                "potioncore.magicShielding", 0, 0, 100));
        for (double points : new double[] {6, 40, 0.5, 0, 6}) {
            slot.setBaseValue(points);
            DefenseFrame frame = reader.read(map, false, false, true);
            assertEquals(points, frame.shielding);
            assertEquals(points == 0, frame.visible(false, false).isEmpty());
            assertEquals(points, frame.visible(false, false, true).shielding);
        }
        assertNull(reader.read(new AttributeMap(), false, false, true).shielding);
    }

    @Test void inheritsNativeOrCustomWithoutDuplicatingShield() {
        DefenseOwnership nativeRow = resolve(false, false, INHERIT, true, true);
        assertFalse(nativeRow.suppressShield || nativeRow.drawShield || nativeRow.replaceArmor);
        DefenseOwnership custom = resolve(true, false, INHERIT, true, true);
        assertTrue(custom.replaceArmor && custom.drawShield && custom.suppressShield);
        DefenseOwnership mixed = resolve(false, true, BARS, true, true);
        assertTrue(mixed.suppressShield && mixed.drawShield && mixed.suppressToughness);
        assertFalse(mixed.replaceArmor);
    }

    @Test void hiddenAndUnavailableOriginalRemainDistinct() {
        DefenseOwnership hidden = resolve(false, false, HIDDEN, true, true);
        assertTrue(hidden.suppressShield);
        assertFalse(hidden.drawShield || hidden.missingAnchor);
        DefenseOwnership conflict = resolve(true, false, ORIGINAL, true, true);
        assertTrue(conflict.missingAnchor);
        assertFalse(conflict.drawShield);
        assertFalse(resolve(false, false, ORIGINAL, true, true).missingAnchor);
    }

    @Test void unknownBridgeFallsBackAndAbsentModKeepsStandaloneArmor() {
        assertSame(DefenseOwnership.NATIVE, resolve(true, true, BARS, true, false));
        DefenseOwnership standalone = resolve(true, true, BARS, false, false);
        assertTrue(standalone.replaceArmor);
        assertFalse(standalone.suppressShield || standalone.drawShield || standalone.suppressToughness);
    }
}

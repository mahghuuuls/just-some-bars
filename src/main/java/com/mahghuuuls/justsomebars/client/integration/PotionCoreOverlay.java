package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.core.DefenseOwnership;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;

import java.util.function.Consumer;

public final class PotionCoreOverlay {
    public interface Installed {}
    private static boolean decoration;

    public static boolean hasNativeDecoration() {
        return decoration;
    }

    public static double sample(IAttributeInstance instance) {
        double value = instance.getAttributeValue();
        String name = instance.getAttribute().getName();
        if (current.replaceArmor && "potioncore.damageResistance".equals(name)) return 1;
        if (current.suppressShield && "potioncore.magicShielding".equals(name)) return 0;
        if (current.suppressToughness && instance.getAttribute() == SharedMonsterAttributes.ARMOR_TOUGHNESS) return 0;
        // The native pass can paint an icon backing even when Forge has no armor to draw.
        if ("potioncore.damageResistance".equals(name)) decoration |= value > 1;
        else decoration |= value > 0;
        return value;
    }
    private static DefenseOwnership current = DefenseOwnership.NATIVE;
    public final boolean present;
    public final boolean verified;

    // Called once at client initialization, independent of player and world lifetimes.
    public static PotionCoreOverlay detect() {
        ModContainer mod = Loader.instance().getIndexedModList().get("potioncore");
        return new PotionCoreOverlay(mod == null ? null : mod.getVersion(), mod != null && installed(),
                message -> LogManager.getLogger("justsomebars").warn(message));
    }

    PotionCoreOverlay(String version, boolean installed, Consumer<String> warning) {
        present = version != null;
        verified = present && installed;
        if (!present) return;
        if (!"1.9_for_1.12.2".equals(version)) {
            warning.accept("Untested Potion Core version " + version + ". Checking overlay capability.");
        }
        if (!verified) {
            warning.accept("Potion Core overlay hook unavailable for " + version + ". Keeping native armor and shielding.");
        }
    }

    private static boolean installed() {
        try {
            Class<?> target = Class.forName("com.tmtravlr.potioncore.PotionCoreEventHandlerClient",
                    false, PotionCoreOverlay.class.getClassLoader());
            return Installed.class.isAssignableFrom(target);
        } catch (ClassNotFoundException | LinkageError failure) {
            return false;
        }
    }

    public static DefenseOwnership frame() {
        return current;
    }

    public static void begin(DefenseOwnership choice) {
        current = choice;
        decoration = false;
    }
}

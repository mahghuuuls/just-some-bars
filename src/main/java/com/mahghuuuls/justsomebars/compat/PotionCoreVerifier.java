package com.mahghuuuls.justsomebars.compat;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Publish the capability marker only after both optional injection sites were transformed. */
public final class PotionCoreVerifier implements IMixinConfigPlugin {
    @Override public void postApply(String name, ClassNode target, String mixin, IMixinInfo info) {
        if (matches(target, "renderOverlaysPre", "DAMAGE_RESISTANCE")
                && matches(target, "renderOverlaysPost", "MAGIC_SHIELDING", "DAMAGE_RESISTANCE", "ARMOR_TOUGHNESS")) {
            target.interfaces.add("com/mahghuuuls/justsomebars/client/integration/PotionCoreOverlay$Installed");
        }
    }

    static boolean matches(ClassNode target, String phase, String... expected) {
        int calls = 0;
        for (MethodNode method : target.methods) {
            if (!phase.equals(method.name)) continue;
            for (AbstractInsnNode node = method.instructions.getFirst(); node != null; node = node.getNext()) {
                if (!(node instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) node;
                if (!target.name.equals(call.owner) || !call.name.contains("jsb$overlay")) continue;
                if (calls >= expected.length || !sourceMatches(call, expected[calls++])) return false;
            }
        }
        return calls == expected.length;
    }

    // Mixin may insert verifier instructions after the attribute lookup. Check the field feeding it.
    private static boolean sourceMatches(MethodInsnNode call, String expected) {
        for (AbstractInsnNode n = call.getPrevious(); n != null; n = n.getPrevious()) {
            if (n instanceof MethodInsnNode && ((MethodInsnNode) n).name.contains("jsb$overlay")) return false;
            if (!(n instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) n;
            if ("ARMOR_TOUGHNESS".equals(expected)) {
                return "net/minecraft/entity/SharedMonsterAttributes".equals(field.owner)
                        && (expected.equals(field.name) || "field_189429_h".equals(field.name));
            }
            return "com/tmtravlr/potioncore/PotionCoreAttributes".equals(field.owner) && expected.equals(field.name);
        }
        return false;
    }

    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode target, String mixin, IMixinInfo info) {}
}

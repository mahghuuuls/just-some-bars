package com.mahghuuuls.justsomebars.compat;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.jupiter.api.Assertions.*;

class PotionCoreVerifierTest {
    @Test void correctCallCountWithAnUnrelatedAttributeCannotEnableTakeover() {
        ClassNode node = new ClassNode();
        node.name = "example/Target";
        MethodNode method = new MethodNode();
        method.name = "renderOverlaysPre";
        node.methods.add(method);
        method.visitFieldInsn(Opcodes.GETSTATIC, "com/tmtravlr/potioncore/PotionCoreAttributes",
                "DAMAGE_RESISTANCE", "Lnet/minecraft/entity/ai/attributes/IAttribute;");
        assertFalse(PotionCoreVerifier.matches(node, method.name, "DAMAGE_RESISTANCE"));
        method.visitMethodInsn(Opcodes.INVOKESTATIC, node.name, "redirect$jsb$overlayDev",
                "(Lnet/minecraft/entity/ai/attributes/IAttributeInstance;)D", false);
        assertTrue(PotionCoreVerifier.matches(node, method.name, "DAMAGE_RESISTANCE"));
        assertFalse(PotionCoreVerifier.matches(node, method.name, "MAGIC_SHIELDING"));
    }
}

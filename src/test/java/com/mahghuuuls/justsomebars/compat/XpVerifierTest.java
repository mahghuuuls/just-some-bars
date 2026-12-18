package com.mahghuuuls.justsomebars.compat;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

class XpVerifierTest {
    private static ClassNode sequence(String pattern) {
        ClassNode gui = new ClassNode();
        gui.name = "Gui";
        MethodNode m = new MethodNode(ACC_PUBLIC, "renderExperience", "(II)V", null, null);
        gui.methods.add(m);
        m.visitLdcInsn("expLevel");
        m.visitVarInsn(ASTORE, 7);
        m.visitVarInsn(ILOAD, 1);
        font(m);
        m.visitVarInsn(ALOAD, 7);
        m.visitMethodInsn(INVOKEVIRTUAL, "net/minecraft/client/gui/FontRenderer",
                "getStringWidth", "(Ljava/lang/String;)I", false);
        m.visitInsn(ISUB);
        m.visitInsn(ICONST_2);
        m.visitInsn(IDIV);
        m.visitVarInsn(ISTORE, 8);
        m.visitVarInsn(ILOAD, 2);
        m.visitIntInsn(BIPUSH, 31);
        m.visitInsn(ISUB);
        m.visitInsn(ICONST_4);
        m.visitInsn(ISUB);
        m.visitVarInsn(ISTORE, 9);
        for (char c : pattern.toCharArray()) {
            font(m);
            m.visitVarInsn(ALOAD, 7);
            m.visitVarInsn(ILOAD, 8);
            if (c == 'R' || c == 'L') {
                m.visitInsn(ICONST_1);
                m.visitInsn(c == 'R' ? IADD : ISUB);
            }
            m.visitVarInsn(ILOAD, 9);
            if (c == 'D' || c == 'U') {
                m.visitInsn(ICONST_1);
                m.visitInsn(c == 'D' ? IADD : ISUB);
            }
            if (c == 'C') m.visitVarInsn(ILOAD, 6);
            else m.visitInsn(ICONST_0);
            m.visitMethodInsn(INVOKEVIRTUAL, "net/minecraft/client/gui/FontRenderer",
                    c == 'X' ? "other" : "drawString", "(Ljava/lang/String;III)I", false);
            m.visitInsn(POP);
        }
        return gui;
    }

    private static void font(MethodNode m) {
        m.visitVarInsn(ALOAD, 0);
        m.visitFieldInsn(GETFIELD, "Gui", "font", "Lnet/minecraft/client/gui/FontRenderer;");
    }

    @Test void onlyOneCompleteOrderedPassCanActivate() {
        assertTrue(XpVerifier.matches(sequence("RLDUC")));
        for (String s : new String[]{"", "RLDU", "RLXUC", "LRDUC", "RLDUCC", "RLDUX"})
            assertFalse(XpVerifier.matches(sequence(s)), s);
    }

    @Test void originOverwriteOrBranchBreaksTheSequence() {
        for (AbstractInsnNode bad : new AbstractInsnNode[]{
                new VarInsnNode(ISTORE, 8), new JumpInsnNode(IFEQ, new LabelNode())}) {
            ClassNode gui = sequence("RLDUC");
            InsnList list = gui.methods.get(0).instructions;
            for (AbstractInsnNode n : list.toArray()) {
                if (n.getOpcode() == POP) {
                    list.insert(n, bad);
                    break;
                }
            }
            assertFalse(XpVerifier.matches(gui));
        }
    }

    @Test void incomingBranchCanRepeatCenterWithoutAddingADrawSite() {
        ClassNode gui = sequence("RLDUC");
        InsnList nodes = gui.methods.get(0).instructions;
        LabelNode label = new LabelNode();
        AbstractInsnNode n = nodes.getLast();
        while (n.getOpcode() != ALOAD || ((VarInsnNode) n).var != 0) n = n.getPrevious();
        nodes.insertBefore(n, label);
        assertTrue(XpVerifier.matches(gui));
        nodes.add(new InsnNode(ICONST_1));
        nodes.add(new JumpInsnNode(IFNE, label));
        assertFalse(XpVerifier.matches(gui));
    }

    @Test void partialRedirectLeavesAllCallsInert() {
        for (int count = 0; count <= 5; count++) {
            XpVerifier plugin = new XpVerifier();
            ClassNode gui = sequence("RLDUC");
            plugin.preApply("Gui", gui, "test.XpMixin", null);
            int changed = 0;
            for (AbstractInsnNode n : gui.methods.get(0).instructions.toArray()) {
                if (n instanceof MethodInsnNode && ((MethodInsnNode) n).name.equals("drawString") && changed++ < count) {
                    MethodInsnNode call = (MethodInsnNode) n;
                    call.owner = gui.name;
                    call.name = "redirect$fixture$jsb$stroke0";
                    call.desc = "(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;IIIII)I";
                    call.setOpcode(INVOKESPECIAL);
                    InsnList args = new InsnList();
                    for (int i = 14; i >= 10; i--) args.add(new VarInsnNode(i >= 12 ? ISTORE : ASTORE, i));
                    args.add(new VarInsnNode(ALOAD, 0));
                    for (int i = 10; i <= 14; i++) args.add(new VarInsnNode(i >= 12 ? ILOAD : ALOAD, i));
                    args.add(new VarInsnNode(ILOAD, 1));
                    args.add(new VarInsnNode(ILOAD, 2));
                    gui.methods.get(0).instructions.insertBefore(call, args);
                }
            }
            plugin.postApply("Gui", gui, "test.XpMixin", null);
            assertEquals(count == 5, !gui.interfaces.isEmpty());
            if (count == 5) {
                gui.interfaces.clear();
                for (AbstractInsnNode n : gui.methods.get(0).instructions.toArray()) {
                    if (n instanceof MethodInsnNode && ((MethodInsnNode) n).name.startsWith("redirect$")) {
                        ((MethodInsnNode) n).name = "redirect$foreign$draw";
                        break;
                    }
                }
                plugin.postApply("Gui", gui, "test.XpMixin", null);
                assertTrue(gui.interfaces.isEmpty(), "Another mod owns the first call");
            }
        }
    }
}

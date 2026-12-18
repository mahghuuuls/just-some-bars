package com.mahghuuuls.justsomebars.compat;

import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

import static org.objectweb.asm.Opcodes.*;

/** Keep an incomplete redirect inert. Only activate a recognized vanilla Forge level sequence. */
public final class XpVerifier implements IMixinConfigPlugin {
    private boolean valid;
    private static final String FONT = "net/minecraft/client/gui/FontRenderer";

    @Override public void preApply(String name, ClassNode target, String mixin, IMixinInfo info) {
        if (mixin.endsWith(".XpMixin")) valid = matches(target);
    }

    @Override public void postApply(String name, ClassNode target, String mixin, IMixinInfo info) {
        if (!valid || !mixin.endsWith(".XpMixin")) return;
        if (matches(target, true)) target.interfaces.add("com/mahghuuuls/justsomebars/client/XpDrawing$Installed");
    }

    private static boolean level(MethodNode m) {
        return "renderExperience".equals(m.name) && "(II)V".equals(m.desc);
    }

    private static boolean draw(MethodInsnNode call) {
        return FONT.equals(call.owner) && ("drawString".equals(call.name) || "func_78276_b".equals(call.name))
                && "(Ljava/lang/String;III)I".equals(call.desc);
    }

    static boolean matches(ClassNode target) { return matches(target, false); }

    // Verify a straight-line block both before and after injection, including the renderer and origin.
    private static boolean matches(ClassNode target, boolean transformed) {
        for (MethodNode m : target.methods) {
            if (!level(m)) continue;
            boolean section = false;
            int calls = 0;
            AbstractInsnNode start = null;
            for (AbstractInsnNode n : m.instructions.toArray()) {
                if (n instanceof LdcInsnNode && "expLevel".equals(((LdcInsnNode) n).cst)) section = true;
                if (section && n.getOpcode() == ASTORE && ((VarInsnNode) n).var == 7) {
                    if (start != null) return false;
                    start = n;
                }
                if (n instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) n;
                    if (draw(call) || call.name.contains("jsb$stroke")) calls++;
                }
            }
            if (calls != 5 || start == null) return false;
            Cursor c = new Cursor(start);
            if (!(c.var(ILOAD, 1) && c.font() && c.var(ALOAD, 7) && c.width()
                    && c.op(ISUB) && c.op(ICONST_2) && c.op(IDIV) && c.var(ISTORE, 8)
                    && c.var(ILOAD, 2) && c.constant31() && c.op(ISUB) && c.op(ICONST_4)
                    && c.op(ISUB) && c.var(ISTORE, 9))) return false;
            for (int i = 0; i < 5; i++) {
                if (!c.font() || !c.var(ALOAD, 7) || !c.axis(8, i) || !c.axis(9, i)) return false;
                if (!(i == 4 ? c.var(ILOAD, 6) : c.op(ICONST_0))) return false;
                if (transformed && !c.arguments()) return false;
                if (!c.call(target.name, transformed) || !c.op(POP)) return false;
            }
            return singleEntry(m, start, c.n);
        }
        return false;
    }

    // Labels from line numbers are harmless. A jump into any stroke could split or repeat the pass.
    private static boolean singleEntry(MethodNode method, AbstractInsnNode start, AbstractInsnNode end) {
        Set<LabelNode> inside = new java.util.HashSet<>();
        for (AbstractInsnNode n = start; n != end; n = n.getNext()) {
            if (n instanceof LabelNode) inside.add((LabelNode) n);
        }
        if (inside.isEmpty()) return true;
        for (TryCatchBlockNode block : method.tryCatchBlocks) if (inside.contains(block.handler)) return false;
        for (AbstractInsnNode n : method.instructions.toArray()) {
            if (n instanceof JumpInsnNode && inside.contains(((JumpInsnNode) n).label)) return false;
            if (n instanceof LookupSwitchInsnNode || n instanceof TableSwitchInsnNode) return false;
        }
        return true;
    }

    private static final class Cursor {
        private AbstractInsnNode n;
        private String renderer, handler;

        Cursor(AbstractInsnNode start) { n = start; }

        boolean op(int code) {
            do { n = n.getNext(); } while (n != null && n.getOpcode() < 0);
            return n != null && n.getOpcode() == code;
        }

        boolean var(int code, int index) {
            return op(code) && ((VarInsnNode) n).var == index;
        }

        boolean constant31() { return op(BIPUSH) && ((IntInsnNode) n).operand == 31; }

        boolean font() {
            if (!var(ALOAD, 0) || !op(GETFIELD)) return false;
            FieldInsnNode field = (FieldInsnNode) n;
            if (renderer == null) renderer = field.owner + "." + field.name;
            return ("L" + FONT + ";").equals(field.desc) && renderer.equals(field.owner + "." + field.name);
        }

        boolean width() {
            if (!op(INVOKEVIRTUAL)) return false;
            MethodInsnNode call = (MethodInsnNode) n;
            return FONT.equals(call.owner) && "(Ljava/lang/String;)I".equals(call.desc)
                    && ("getStringWidth".equals(call.name) || "func_78256_a".equals(call.name));
        }

        boolean axis(int slot, int i) {
            return var(ILOAD, slot) && (i / 2 != slot - 8 || op(ICONST_1) && op(i % 2 == 0 ? IADD : ISUB));
        }

        // Mixin spills the original receiver and four arguments, then adds the HUD dimensions.
        boolean arguments() {
            if (!op(ISTORE)) return false;
            int base = ((VarInsnNode) n).var - 4;
            return base >= 10 && var(ISTORE, base + 3) && var(ISTORE, base + 2)
                    && var(ASTORE, base + 1) && var(ASTORE, base) && var(ALOAD, 0)
                    && var(ALOAD, base) && var(ALOAD, base + 1) && var(ILOAD, base + 2)
                    && var(ILOAD, base + 3) && var(ILOAD, base + 4) && var(ILOAD, 1) && var(ILOAD, 2);
        }

        boolean call(String target, boolean transformed) {
            if (!transformed) return op(INVOKEVIRTUAL) && draw((MethodInsnNode) n);
            if (!op(INVOKESPECIAL)) return false;
            MethodInsnNode call = (MethodInsnNode) n;
            if (handler == null) handler = call.name;
            return target.equals(call.owner) && handler.equals(call.name) && handler.startsWith("redirect$")
                    && (handler.endsWith("$jsb$stroke0") || handler.endsWith("$jsb$stroke1"))
                    && ("(L" + FONT + ";Ljava/lang/String;IIIII)I").equals(call.desc);
        }
    }

    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
}

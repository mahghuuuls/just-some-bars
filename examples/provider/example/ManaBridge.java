package example;

import com.mahghuuuls.justsomebars.api.JustSomeBars;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Hud;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Install from client post-init. Keep this outer class loadable without JSB. */
public final class ManaBridge implements AutoCloseable {
    public static final class Mana {
        public final double current;
        public final double maximum;

        public Mana(double current, double maximum) {
            this.current = current;
            this.maximum = maximum;
        }
    }

    private BooleanSupplier nativeDraw = () -> true;
    private Runnable release = () -> {};

    public boolean connect(boolean loaded, Supplier<Mana> snapshot, String icon) {
        close();
        if (!loaded) return false;
        try {
            return Probe.supported() && V1.attach(this, snapshot, icon);
        } catch (LinkageError unsupported) {
            return false;
        }
    }

    public boolean useNative() {
        return nativeDraw.getAsBoolean();
    }

    @Override public void close() {
        release.run();
        release = () -> {};
        nativeDraw = () -> true;
    }

    private static final class Probe {
        static boolean supported() {
            return JustSomeBars.generation() == 1;
        }
    }

    private static final class V1 {
        static boolean attach(ManaBridge bridge, Supplier<Mana> snapshot, String icon) {
            Entry mana = new Entry("jawms:mana", "Mana", icon, EnumSet.allOf(Entry.Mode.class),
                    Entry.Mode.INSIDE, Entry.Side.RIGHT, 20, 0x4385ed, 10);
            Registration handle = Hud.register(1, "jawms", mana, () -> {
                Mana value = snapshot.get();
                return value == null ? Reading.PENDING : Reading.resource(value.current, value.maximum);
            });
            if (handle.result() != Registration.Result.ACCEPTED) return false;
            bridge.nativeDraw = () -> handle.display() == Registration.Display.ORIGINAL;
            bridge.release = handle::release;
            return true;
        }
    }
}

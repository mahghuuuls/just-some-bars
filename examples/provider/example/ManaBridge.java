package example;

import com.mahghuuuls.justsomebars.api.JustSomeBars;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Hud;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.LongPredicate;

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
    private static final LongPredicate IGNORE = sequence -> false;
    private Supplier<LongPredicate> feedback = () -> IGNORE;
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

    /** Keep this callback with the original synchronized profile, never with a delayed packet alone. */
    public LongPredicate bindShortages() {
        return feedback.get();
    }

    @Override public void close() {
        release.run();
        feedback = () -> IGNORE;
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
            Entry mana = definition(icon);
            Registration handle = Hud.register(1, "jawms", mana, () -> {
                Mana value = snapshot.get();
                return value == null ? Reading.PENDING : Reading.resource(value.current, value.maximum);
            });
            if (handle.result() != Registration.Result.ACCEPTED) return false;
            bridge.nativeDraw = () -> handle.display() == Registration.Display.ORIGINAL;
            bridge.release = handle::release;
            bridge.feedback = () -> {
                try {
                    return Signals.bind(handle);
                } catch (LinkageError olderGenerationOne) {
                    return IGNORE;
                }
            };
            return true;
        }
        private static Entry definition(String icon) {
            try {
                return new Entry("jawms:mana", "Mana", icon, EnumSet.allOf(Entry.Mode.class),
                        Entry.Mode.INSIDE, Entry.Side.RIGHT, 20, 0x4385ed, 10, true);
            } catch (NoSuchMethodError olderGenerationOne) {
                return new Entry("jawms:mana", "Mana", icon, EnumSet.allOf(Entry.Mode.class),
                        Entry.Mode.INSIDE, Entry.Side.RIGHT, 20, 0x4385ed, 10);
            }
        }
    }

    private static final class Signals {
        static LongPredicate bind(Registration registration) {
            return registration.feedback()::confirmedShortage;
        }
    }
}

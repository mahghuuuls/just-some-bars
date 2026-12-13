package com.mahghuuuls.justsomebars.core;

import java.util.function.Consumer;
import java.util.function.IntSupplier;

/** Quarantine a faulty vanilla replacement without changing any saved ownership choice. */
public final class SurvivalMeter {
    private final Consumer<RuntimeException> report;
    private boolean failed;

    public SurvivalMeter(Consumer<RuntimeException> report) {
        this.report = report;
    }

    public Integer read(IntSupplier reader) {
        if (!failed) {
            try {
                return reader.getAsInt();
            } catch (RuntimeException failure) {
                disable(failure);
            }
        }
        return null;
    }

    public void draw(Runnable renderer) {
        if (failed) return;
        try {
            renderer.run();
        } catch (RuntimeException failure) {
            disable(failure);
        }
    }

    private void disable(RuntimeException failure) {
        failed = true;
        report.accept(failure);
    }
}

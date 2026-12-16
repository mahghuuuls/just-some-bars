package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.core.HudTrace.Reason;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import static com.mahghuuuls.justsomebars.core.SurvivalLayout.MOUNT;

/** The event owns eligibility. Only a prepared replacement may take the native pass. */
public final class MountMeter {
    private final Consumer<Throwable> report;
    private boolean recovering;
    private boolean warned;

    public MountMeter(Consumer<Throwable> report) { this.report = report; }

    private void failure(Throwable failure) {
        if (!warned) report.accept(failure);
        warned = true;
    }

    public boolean prepare(SurvivalLayout layout, SurvivalLayout.Stack stack, boolean canceled,
                           Supplier<Reading> read, ToIntFunction<Reading> measure, HudTrace trace) {
        Display owner = layout.owner(MOUNT, Display.BARS);
        Reason reason;
        Reading value = Reading.ABSENT;
        if (canceled) {
            reason = Reason.CANCELED;
        } else if (owner == Display.HIDDEN) {
            reason = Reason.HIDDEN;
        } else if (owner == Display.ORIGINAL) {
            reason = layout.pending(MOUNT) ? Reason.LOCKED : Reason.ORIGINAL;
        } else if (recovering) {
            recovering = false;
            reason = Reason.DRAW_FAILED;
            owner = Display.ORIGINAL;
        } else {
            reason = Reason.READ_FAILED;
            try {
                Reading sample = read.get();
                if (sample != null && sample.state == Reading.State.AVAILABLE && sample.range == Reading.Range.MAXIMUM) {
                    value = sample;
                    reason = Reason.MEASURE_FAILED;
                    if (stack.acceptMount(value, measure.applyAsInt(value))) reason = Reason.UNKNOWN;
                }
            } catch (RuntimeException | LinkageError failure) {
                failure(failure);
            }
            if (reason != Reason.UNKNOWN) owner = Display.ORIGINAL;
        }
        if (trace != null) trace.record(MOUNT, "minecraft", value, owner, HudTrace.Rule.AVAILABLE, reason);
        return !canceled && owner != Display.ORIGINAL;
    }

    public void draw(Runnable draw, HudTrace trace) {
        try {
            draw.run();
            warned = false;
            if (trace != null) trace.drawn(MOUNT);
        } catch (RuntimeException | LinkageError failure) {
            recovering = true;
            if (trace != null) trace.result(MOUNT, Reason.DRAW_FAILED);
            failure(failure);
        }
    }
}

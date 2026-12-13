package com.mahghuuuls.justsomebars.api.v1;

/**
 * Client-thread capability for one registration in one player session.
 * Capture it when the authoritative stream is bound. Never rebind delayed messages.
 * A false result never changes gameplay or requires a retry.
 */
public interface Feedback {
    enum Effect { FLASH, PULSE, FADE }

    /** True for a fresh, confirmed attempt, even when the visual is suppressed.
     * Use strictly increasing, nonnegative sequence numbers. Deliver in order. */
    boolean confirmedShortage(long sequence);

    /** Cosmetic request only. Does not reveal a temporarily hidden entry. */
    boolean request(Effect effect);

    /** No active session, rejected registration or unsupported implementation. */
    Feedback NONE = new Feedback() {
        public boolean confirmedShortage(long sequence) { return false; }
        public boolean request(Effect effect) { return false; }
    };
}

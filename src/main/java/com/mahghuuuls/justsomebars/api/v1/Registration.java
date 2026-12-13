package com.mahghuuuls.justsomebars.api.v1;

/** Client-thread handle. Rejected handles are inert. Never cache the display decision. */
public interface Registration {
    enum Result { ACCEPTED, DUPLICATE, INVALID, INCOMPATIBLE, NOT_READY, WRONG_THREAD }
    enum Display { ORIGINAL, BARS, HIDDEN }

    /** Initial outcome, unchanged after release. */
    Result result();

    /** Query at native draw time, after Pre ALL. Only ORIGINAL permits native drawing. */
    Display display();

    /** Obtain on the client thread for the current player, independently of overlay rendering.
     * Keep the returned capability with its source session. It expires on release or player change. */
    default Feedback feedback() { return Feedback.NONE; }

    /** Idempotent. During a captured overlay pass, the change takes effect next pass. */
    void release();
}

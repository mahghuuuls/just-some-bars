package com.mahghuuuls.justsomebars.core;

/** Remember the measured width while a present fixed rating is temporarily hidden. */
public final class RatingSlot {
    private int reserved;

    public int advance(boolean fixed, int visibleWidth, int minimum) {
        if (!fixed) {
            reserved = 0;
            return visibleWidth;
        }
        reserved = Math.max(reserved, Math.max(visibleWidth, minimum));
        return reserved;
    }
}

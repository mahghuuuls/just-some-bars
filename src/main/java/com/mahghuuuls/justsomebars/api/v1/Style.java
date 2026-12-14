package com.mahghuuuls.justsomebars.api.v1;

/** Client texture declaration. Fills repeat horizontally. Frames use four-pixel fixed corners. */
public final class Style {
    public enum Kind {
        FILL(16, 8), FRAME(9, 9);

        public final int width, height;

        Kind(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    public final Kind kind;
    public final String id, label, texture;

    /** Both ID and PNG location are namespaced. Use a standalone texture, not an atlas. */
    public Style(Kind kind, String id, String label, String texture) {
        this.kind = kind;
        this.id = id;
        this.label = label;
        this.texture = texture;
    }
}

package com.mahghuuuls.justsomebars.core;

/** Native level preferences. Coordinates are GUI units, snapped at the current display scale. */
public final class XpLevel {
    public enum Position { AUTOMATIC, LEFT, RIGHT, VANILLA }
    public static final XpLevel DEFAULT = new XpLevel(Position.AUTOMATIC, 100, 0);
    public final Position position;
    public final int percent, offset;

    public XpLevel(Position position, int percent, int offset) {
        if (position == null || !validSize(percent) || !validOffset(offset)) throw new IllegalArgumentException();
        this.position = position;
        this.percent = percent;
        this.offset = offset;
    }

    public static boolean validSize(int n) { return n >= 75 && n <= 150; }
    public static boolean validOffset(int n) { return n >= -12 && n <= 12; }

    public enum Obstacle { NONE, SIZE, EDGE, OFFHAND, COOLDOWN, ROWS, BOTH }

    public static final class Placement {
        public final Position side;
        public final float x, y, scale;
        public final Obstacle obstacle;
        public final boolean fallback;

        private Placement(Position side, float x, float y, float scale, Obstacle obstacle) {
            this.side = side;
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.obstacle = obstacle;
            fallback = obstacle != Obstacle.NONE;
        }
    }

    /** A positive obstacle side is right, negative left and zero absent. */
    public Placement place(HudGroups.Frame frame, int w, int h, int digits, int fontHeight,
                           int gui, float standard, int offhand, int cooldown) {
        int x = (w - digits) / 2;
        int y = h - 35;
        boolean auto = position == Position.AUTOMATIC;
        if (position == Position.VANILLA || !frame.ready(w, h) || gui < 1 || digits <= 0 || digits > w
                || fontHeight < 3 || fontHeight > h || !(standard > 0) || !Float.isFinite(standard))
            return new Placement(Position.VANILLA, x, y, 1, position == Position.VANILLA ? Obstacle.NONE : Obstacle.SIZE);
        if (auto && !frame.occupied(x - 1, y - 1, digits + 2, fontHeight + 2))
            return new Placement(Position.VANILLA, x, y, 1, Obstacle.NONE);

        float scale = standard * percent / 100F;
        if (gui == 1) scale = Math.max(1, scale);
        // Below one screen pixel per source pixel entire bitmap strokes can vanish.
        if (scale * gui < 1 || scale * digits > w || scale * fontHeight > h)
            return new Placement(Position.VANILLA, x, y, 1, Obstacle.SIZE);
        float top = Math.round((h - 26.5F + offset - (fontHeight - 2) * scale / 2) * gui) / (float) gui;
        int first = position == Position.LEFT ? -1 : 1;
        Obstacle blocked = Obstacle.NONE;
        for (int side = first; ; side = -side) {
            float anchor = Math.max(95, 94 + scale);
            float left = w / 2 + (side > 0 ? anchor : -anchor - digits * scale);
            left = (side > 0 ? (float) Math.ceil(left * gui) : (float) Math.floor(left * gui)) / gui;
            // Occupied rows and native boundaries are integral. Round out the transformed outline.
            int l = (int) Math.floor(left - scale), r = (int) Math.ceil(left + digits * scale);
            int t = (int) Math.floor(top - scale), b = (int) Math.ceil(top + (fontHeight - 1) * scale);
            if (l < 0 || r > w || t < 0 || b > h) blocked = Obstacle.EDGE;
            else if (side == offhand && b > h - 23) blocked = Obstacle.OFFHAND;
            else if (side == cooldown && b > h - 20) blocked = Obstacle.COOLDOWN;
            else if (frame.occupied(l, t, r - l, b - t)) blocked = Obstacle.ROWS;
            else return new Placement(side > 0 ? Position.RIGHT : Position.LEFT, left, top, scale, blocked);
            if (side != first) break;
        }
        return new Placement(Position.VANILLA, x, y, 1, Obstacle.BOTH);
    }
}

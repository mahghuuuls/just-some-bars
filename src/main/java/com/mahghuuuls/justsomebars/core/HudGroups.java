package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry.Side;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Scaled GUI coordinates. Only membership, order and the anchor transform are preferences. */
public final class HudGroups {
    public enum Anchor { TOP_LEFT, TOP_CENTER, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, HOTBAR_LEFT, HOTBAR_RIGHT }
    public enum Growth { UP, DOWN }

    public static final class Box {
        public final int left, bottom, width, height;

        public Box(int left, int bottom, int width, int height) {
            this.left = left;
            this.bottom = bottom;
            this.width = width;
            this.height = height;
        }

        public int edge(Side side) { return side == Side.LEFT ? left + width : left; }
        public boolean clipped(int w, int h) {
            return left < 0 || bottom > h || left + width > w || bottom < height;
        }
        public boolean intersects(Box other) {
            return left < other.left + other.width && other.left < left + width
                    && bottom > other.bottom - other.height && other.bottom > bottom - height;
        }
    }

    public static final class Group {
        public final Anchor anchor;
        public final Growth growth;
        public final int x, y;

        Group(Anchor anchor, Growth growth, int x, int y) {
            this.anchor = anchor;
            this.growth = growth;
            this.x = x;
            this.y = y;
        }

        int left(int screen, int width) {
            switch (anchor) {
                case TOP_CENTER: return (screen - width) / 2 + x;
                case TOP_RIGHT: case BOTTOM_RIGHT: return screen - width + x;
                case HOTBAR_LEFT: return screen / 2 - width + x;
                case HOTBAR_RIGHT: return screen / 2 + x;
                default: return x;
            }
        }

        int baseline(int screen, int left, int right) {
            switch (anchor) {
                case HOTBAR_LEFT: return screen + 9 - left + y;
                case HOTBAR_RIGHT: return screen + 9 - right + y;
                case BOTTOM_LEFT: case BOTTOM_RIGHT: return screen + y;
                default: return y;
            }
        }
    }

    private static final class Item {
        final String id;
        final Side side;
        final int suggested;
        final Group group;
        final int order;
        final boolean explicit;

        Item(String id, Side side, int suggested, Group group, Integer order) {
            this.id = id;
            this.side = side;
            this.suggested = suggested;
            this.group = group;
            this.explicit = order != null;
            this.order = explicit ? order : suggested;
        }
    }

    private static final Comparator<Item> ORDER = Comparator.comparingInt((Item i) -> i.order)
            .thenComparing(i -> !i.explicit).thenComparing(i -> i.id);

    private final Map<String, Group> groups = new HashMap<>();
    private final Map<String, String> membership = new HashMap<>();
    private final Map<String, Integer> order = new HashMap<>();
    private final Map<String, Item> items = new HashMap<>();
    private final List<Item> sorted = new ArrayList<>();
    private boolean dirty;
    private Frame previous;

    private static final Group LEFT_DEFAULT = new Group(Anchor.HOTBAR_LEFT, Growth.UP, -1, 0);
    private static final Group RIGHT_DEFAULT = new Group(Anchor.HOTBAR_RIGHT, Growth.UP, 1, 0);

    public HudGroups() {
        groups.put("left", LEFT_DEFAULT);
        groups.put("right", RIGHT_DEFAULT);
    }

    public static boolean builtIn(Group group) {
        return group == LEFT_DEFAULT || group == RIGHT_DEFAULT;
    }

    public Group get(String name) { return groups.get(name); }

    public String groupOf(String id, Side fallback) {
        String name = membership.get(id);
        if (groups.containsKey(name)) return name;
        Item item = items.get(id);
        return (item == null ? fallback : item.side) == Side.RIGHT ? "right" : "left";
    }

    public java.util.Set<String> names() { return new java.util.TreeSet<>(groups.keySet()); }

    public void group(String name, Anchor anchor, Growth growth, int x, int y) {
        groups.put(name, new Group(anchor, growth, x, y));
        items.clear();
        dirty = true;
    }

    public void assign(String id, String group, Integer position) {
        if (group == null) membership.remove(id);
        else membership.put(id, group);
        if (position == null) order.remove(id);
        else order.put(id, position);
        forget(id);
    }

    public void forget(String id) {
        if (items.remove(id) != null) dirty = true;
    }

    private void include(String id, Side side, int suggestion) {
        Item existing = items.get(id);
        if (existing != null && existing.side == side && existing.suggested == suggestion) return;
        Group fallback = groups.get(side == Side.LEFT ? "left" : "right");
        Group group = groups.getOrDefault(membership.get(id), fallback);
        items.put(id, new Item(id, side, suggestion, group, order.get(id)));
        dirty = true;
    }

    private static final class Size {
        final int width, height, gap;
        Size(int width, int height, int gap) {
            this.width = width;
            this.height = height;
            this.gap = gap;
        }
    }

    private static final class Overhang {
        final int above, below, left;

        Overhang(int above, int below, int left) {
            this.above = Math.max(0, above);
            this.below = Math.max(0, below);
            this.left = Math.max(0, left);
        }
    }

    /** Collect only visible and reserved rows, then place once after native HUD reservations. */
    public final class Frame {
        private final Map<String, Size> sizes = new HashMap<>();
        private Map<String, Box> boxes = java.util.Collections.emptyMap();
        private int screenWidth, screenHeight, baseLeft, baseRight;
        private boolean placed;
        private Map<String, Overhang> overflow;
        private final Map<Group, List<Item>> ratings = new HashMap<>();
        private int leftHeight, rightHeight, hotbarClearance, textClearance;

        public void rating(String id, int suggested, int width, int height, int gap) {
            if (width == 0) return;
            add(id, Side.LEFT, suggested, width, height, gap);
            Item item = items.get(id);
            ratings.computeIfAbsent(item.group, unused -> new ArrayList<>()).add(item);
        }

        public void add(String id, Side side, int suggested, int width, int height, int gap) {
            include(id, side, suggested);
            Size cached = previous == null ? null : previous.sizes.get(id);
            if (cached == null || cached.width != width || cached.height != height || cached.gap != gap) {
                cached = new Size(width, height, gap);
            }
            sizes.put(id, cached);
        }

        public void place(int w, int h, int left, int right) {
            // Size instances are shared only for identical measurements. Never cache readings or animation state.
            if (!dirty && previous != null && previous != this && w == previous.screenWidth && h == previous.screenHeight
                    && left == previous.baseLeft && right == previous.baseRight && sizes.equals(previous.sizes)
                    && ratings.equals(previous.ratings)) {
                screenWidth = w;
                screenHeight = h;
                boxes = previous.boxes;
                placed = true;
                leftHeight = previous.leftHeight;
                rightHeight = previous.rightHeight;
                hotbarClearance = previous.hotbarClearance;
                return;
            }
            screenWidth = w;
            screenHeight = h;
            baseLeft = left;
            baseRight = right;
            if (dirty) {
                sorted.clear();
                sorted.addAll(items.values());
                sorted.sort(ORDER);
                dirty = false;
            }
            boxes = new LinkedHashMap<>();
            leftHeight = left;
            rightHeight = right;
            hotbarClearance = 0;
            Map<Group, Integer> cursor = new HashMap<>();
            Map<Group, List<Item>> orderedRatings = new HashMap<>();
            ratings.forEach((group, members) -> {
                List<Item> cells = new ArrayList<>(members);
                cells.sort(ORDER);
                orderedRatings.put(group, cells);
            });
            for (Item item : sorted) {
                Size size = sizes.get(item.id);
                if (size == null) continue;
                Group group = item.group;
                List<Item> cells = orderedRatings.get(group);
                boolean numeric = cells != null && cells.contains(item);
                if (numeric) {
                    if (cells.get(0) != item) continue;
                    int width = 0, height = 0, step = 0;
                    for (Item cell : cells) {
                        Size s = sizes.get(cell.id);
                        width += s.width;
                        height = Math.max(height, s.height);
                        step = Math.max(step, s.height + s.gap);
                    }
                    size = new Size(width, height, step - height);
                }
                boolean top = group.anchor == Anchor.TOP_LEFT || group.anchor == Anchor.TOP_CENTER
                        || group.anchor == Anchor.TOP_RIGHT;
                boolean up = group.growth == Growth.UP;
                int baseline = group.baseline(h, left, right);
                int first = baseline + (top ? size.height : 0);
                int bottom = cursor.getOrDefault(group, first - (up ? 0 : size.height)) + (up ? 0 : size.height);
                int next = up ? bottom - size.height - size.gap : bottom + size.gap;
                cursor.put(group, next);
                int x = group.left(w, size.width);
                if (numeric) {
                    if (group.anchor == Anchor.HOTBAR_LEFT) x = group.left(w, Math.max(91, size.width));
                    for (Item cell : cells) {
                        Size s = sizes.get(cell.id);
                        boxes.put(cell.id, new Box(x, bottom, s.width, size.height));
                        x += s.width;
                    }
                } else boxes.put(item.id, new Box(x, bottom, size.width, size.height));
                int clearance = h + 9 - bottom + size.height + size.gap;
                if (group.anchor == Anchor.HOTBAR_LEFT || group.anchor == Anchor.HOTBAR_RIGHT) {
                    hotbarClearance = Math.max(hotbarClearance, h - bottom + size.height);
                }
                if (group.anchor == Anchor.HOTBAR_LEFT) leftHeight = Math.max(leftHeight, clearance);
                if (group.anchor == Anchor.HOTBAR_RIGHT) rightHeight = Math.max(rightHeight, clearance);
            }
            placed = true;
            previous = this;
        }

        public List<String> entries() { return new ArrayList<>(boxes.keySet()); }

        public Box box(String id) { return boxes.get(id); }
        public int leftHeight() { return leftHeight; }
        public int rightHeight() { return rightHeight; }

        /** Each native draw reserves its text band for the subsequent chat pass. */
        public int textOffset(int original, boolean message, int height) {
            if (hotbarClearance == 0) return original;
            // The item uses its top. The action message is drawn four pixels above its anchor.
            int anchor = message ? 4 : 0;
            int offset = Math.max(original, Math.min(hotbarClearance + (message ? 20 : 11),
                    height - (message ? 5 : 14)));
            // GuiNewChat translates down eight pixels. Leave three more above the text.
            if (offset > original) textClearance = Math.max(textClearance, offset + anchor + 8 + 3);
            return offset;
        }

        public int textClearance() { return textClearance; }

        /** Additional extents affect collisions only, even when nominal boxes are reused. */
        public void overflow(String id, int above, int below, int left) {
            if (above <= 0 && below <= 0 && left <= 0) return;
            if (overflow == null) overflow = new HashMap<>();
            overflow.put(id, new Overhang(above, below, left));
        }

        boolean occupied(int x, int y, int width, int height) {
            for (Map.Entry<String, Box> row : boxes.entrySet()) {
                Box box = row.getValue();
                Overhang extra = overflow == null ? null : overflow.get(row.getKey());
                int left = box.left - (extra == null ? 0 : extra.left);
                int bottom = box.bottom + (extra == null ? 0 : extra.below);
                int top = box.bottom - box.height - (extra == null ? 0 : extra.above);
                if (x < box.left + box.width && x + width > left && y < bottom && y + height > top) return true;
            }
            return false;
        }

        boolean ready(int w, int h) {
            return placed && w == screenWidth && h == screenHeight;
        }
    }
}
